// SPDX-License-Identifier: LGPL-3.0-only - additional attribution terms in NOTICE.md
package dev.hopline.forge.boot;

import org.spongepowered.asm.service.IMixinServiceBootstrap;

public final class MixinHostBootstrap implements IMixinServiceBootstrap {
    @Override public String getName() { return "Hopline"; }
    @Override public String getServiceClassName() { return MixinHost.class.getName(); }
    @Override public void bootstrap() {}
}
