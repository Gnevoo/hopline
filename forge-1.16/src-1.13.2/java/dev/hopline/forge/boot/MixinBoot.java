// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge.boot;

import cpw.mods.modlauncher.api.IEnvironment;
import cpw.mods.modlauncher.api.ITransformationService;
import cpw.mods.modlauncher.api.ITransformer;
import cpw.mods.modlauncher.api.ITransformerVotingContext;
import cpw.mods.modlauncher.api.TransformerVoteResult;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarFile;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;

/**
 * Forge 1.13.2 has no Mixin and its ModLauncher is older than any Mixin supports, so Hopline brings Mixin along and
 * runs it as a plain ModLauncher transformer. Jars name their configs in MixinConfigs, as on newer Forge.
 */
public final class MixinBoot implements ITransformationService {
    private static final Logger LOG = LogManager.getLogger("Hopline");
    /** Classes and resources of the jars that have mixins, before the game's own loader exists. */
    static URLClassLoader mods;
    private final List<String> configs = new ArrayList<>();
    /** By name: two equal targets of ModLauncher are not equal to Java, and the class would be changed twice. */
    private final Set<String> targets = new HashSet<>();

    @Override public String name() { return "hopline_mixin"; }
    private ClassLoader context;

    @Override public void initialize(IEnvironment environment) {
        // Forge asks the thread's loader for its mod locators: let it find OwnJarLocator
        context = Thread.currentThread().getContextClassLoader();
        Thread.currentThread().setContextClassLoader(MixinBoot.class.getClassLoader());
    }

    @Override public void onLoad(IEnvironment environment, Set<String> otherServices) {}

    @Override public void beginScanning(IEnvironment environment) {}

    static byte[] read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
        return out.toByteArray();
    }

    private void findMixins() throws IOException {
        List<URL> urls = new ArrayList<>();
        File[] files = net.minecraftforge.fml.loading.FMLPaths.MODSDIR.get().toFile().listFiles((d, n) -> n.toLowerCase(java.util.Locale.ROOT).endsWith(".jar"));
        for (File file : files == null ? new File[0] : files) {
            try (JarFile jar = new JarFile(file)) {
                String names = jar.getManifest() == null ? null : jar.getManifest().getMainAttributes().getValue("MixinConfigs");
                if (names == null) continue;
                urls.add(file.toURI().toURL());
                Collections.addAll(configs, names.split(","));
            }
        }
        mods = new URLClassLoader(urls.toArray(new URL[0]), null);
        for (String config : configs) {
            com.google.gson.JsonObject json;
            try (InputStream in = mods.getResourceAsStream(config)) {
                json = new com.google.gson.JsonParser().parse(new String(read(in), "UTF-8")).getAsJsonObject();
            }
            String pkg = json.get("package").getAsString().replace('.', '/') + "/";
            for (String key : new String[] {"mixins", "client"}) {
                if (!json.has(key)) continue;
                for (com.google.gson.JsonElement name : json.getAsJsonArray(key)) {
                    try (InputStream in = mods.getResourceAsStream(pkg + name.getAsString().replace('.', '/') + ".class")) {
                        if (in == null) throw new IOException("Missing mixin " + name);
                        ClassNode node = new ClassNode();
                        new ClassReader(read(in)).accept(node, ClassReader.SKIP_CODE);
                        addTargets(node);
                    }
                }
            }
        }
    }

    private void addTargets(ClassNode mixin) {
        for (AnnotationNode a : mixin.invisibleAnnotations) {
            if (!a.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;")) continue;
            for (int i = 0; i < a.values.size(); i += 2) {
                Object key = a.values.get(i);
                if (!key.equals("value") && !key.equals("targets")) continue;
                for (Object target : (List<?>) a.values.get(i + 1)) {
                    targets.add(target instanceof Type ? ((Type) target).getInternalName() : target.toString().replace('.', '/'));
                }
            }
        }
    }

    @Override public List<ITransformer> transformers() {
        Thread.currentThread().setContextClassLoader(context);
        try {
            findMixins();
        } catch (IOException e) {
            throw new IllegalStateException("Hopline could not read its mixins", e);
        }
        LOG.info("Mixin configs {} for {} classes", configs, targets.size());
        return Collections.singletonList(new Applier());
    }

    private final class Applier implements ITransformer<ClassNode> {
        private Object transformer;
        private Method transformClass;

        @Override public Set<Target> targets() {
            Set<Target> all = new HashSet<>();
            for (String name : targets) all.add(Target.targetClass(name));
            return all;
        }

        @Override public TransformerVoteResult castVote(ITransformerVotingContext context) { return TransformerVoteResult.YES; }

        @Override public synchronized ClassNode transform(ClassNode node, ITransformerVotingContext context) {
            ClassLoader previous = Thread.currentThread().getContextClassLoader();
            Thread.currentThread().setContextClassLoader(MixinBoot.class.getClassLoader());
            try {
                if (transformer == null) start();
                transformClass.invoke(transformer, MixinEnvironment.getCurrentEnvironment(), node.name.replace('/', '.'), node);
                return node;
            } catch (ReflectiveOperationException e) {
                Throwable cause = e.getCause() == null ? e : e.getCause();
                LOG.error("Mixins of {} failed", node.name, cause);
                throw new IllegalStateException("Mixins of " + node.name + " failed", cause);
            } finally {
                Thread.currentThread().setContextClassLoader(previous);
            }
        }

        private void start() throws ReflectiveOperationException {
            MixinBootstrap.init();
            for (String config : configs) Mixins.addConfiguration(config);
            Class<?> type = Class.forName("org.spongepowered.asm.mixin.transformer.MixinTransformer");
            Constructor<?> constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            transformer = constructor.newInstance();
            transformClass = type.getDeclaredMethod("transformClass", MixinEnvironment.class, String.class, ClassNode.class);
            transformClass.setAccessible(true);
        }
    }
}
