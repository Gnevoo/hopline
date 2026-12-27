// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge.boot;

import cpw.mods.modlauncher.Launcher;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.net.URL;
import java.util.Collection;
import java.util.Collections;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.launch.platform.container.ContainerHandleVirtual;
import org.spongepowered.asm.launch.platform.container.IContainerHandle;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.service.IClassBytecodeProvider;
import org.spongepowered.asm.service.IClassProvider;
import org.spongepowered.asm.service.IClassTracker;
import org.spongepowered.asm.service.IMixinAuditTrail;
import org.spongepowered.asm.service.IMixinService;
import org.spongepowered.asm.service.ITransformerProvider;
import org.spongepowered.asm.util.ReEntranceLock;

/** What Mixin asks of the platform it runs on: where classes and resources come from. */
public final class MixinHost implements IMixinService, IClassProvider, IClassBytecodeProvider {
    private final ReEntranceLock lock = new ReEntranceLock(1);
    private static ClassLoader game;

    static ClassLoader game() {
        if (game == null) {
            try {
                Field field = Launcher.class.getDeclaredField("classLoader");
                field.setAccessible(true);
                game = (ClassLoader) field.get(Launcher.INSTANCE);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        return game;
    }

    private static URL find(String path) {
        URL url = MixinBoot.mods.findResource(path);
        return url != null || game() == null ? url : game().getResource(path);
    }

    @Override public String getName() { return "Hopline"; }
    @Override public boolean isValid() { return true; }
    @Override public void prepare() {}
    @Override public MixinEnvironment.Phase getInitialPhase() { return MixinEnvironment.Phase.DEFAULT; }
    @Override public void init() {}
    @Override public void beginPhase() {}
    @Override public void checkEnv(Object source) {}
    @Override public ReEntranceLock getReEntranceLock() { return lock; }
    @Override public IClassProvider getClassProvider() { return this; }
    @Override public IClassBytecodeProvider getBytecodeProvider() { return this; }
    @Override public ITransformerProvider getTransformerProvider() { return null; }
    @Override public IClassTracker getClassTracker() { return null; }
    @Override public IMixinAuditTrail getAuditTrail() { return null; }
    @Override public Collection<String> getPlatformAgents() { return Collections.emptyList(); }
    @Override public IContainerHandle getPrimaryContainer() { return new ContainerHandleVirtual("Hopline"); }
    @Override public Collection<IContainerHandle> getMixinContainers() { return Collections.emptyList(); }
    @Override public String getSideName() { return "CLIENT"; }
    @Override public MixinEnvironment.CompatibilityLevel getMinCompatibilityLevel() { return MixinEnvironment.CompatibilityLevel.JAVA_8; }
    @Override public MixinEnvironment.CompatibilityLevel getMaxCompatibilityLevel() { return null; }

    @Override public InputStream getResourceAsStream(String name) {
        try {
            URL url = find(name);
            return url == null ? null : url.openStream();
        } catch (IOException e) {
            return null;
        }
    }

    @Override public URL[] getClassPath() { return new URL[0]; }
    @Override public Class<?> findClass(String name) throws ClassNotFoundException { return findClass(name, true); }
    @Override public Class<?> findClass(String name, boolean initialize) throws ClassNotFoundException {
        return Class.forName(name, initialize, game() == null ? getClass().getClassLoader() : game());
    }
    @Override public Class<?> findAgentClass(String name, boolean initialize) throws ClassNotFoundException {
        return Class.forName(name, initialize, getClass().getClassLoader());
    }

    @Override public ClassNode getClassNode(String name) throws ClassNotFoundException, IOException { return getClassNode(name, true); }
    @Override public ClassNode getClassNode(String name, boolean transform) throws ClassNotFoundException, IOException {
        String path = name.replace('.', '/') + ".class";
        try (InputStream in = getResourceAsStream(path)) {
            if (in == null) throw new ClassNotFoundException(name);
            ClassNode node = new ClassNode();
            new ClassReader(MixinBoot.read(in)).accept(node, ClassReader.EXPAND_FRAMES);
            return node;
        }
    }
}
