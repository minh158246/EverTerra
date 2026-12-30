package com.everterra.height14400;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
/** Fail closed before Minecraft Main; Mixin plugin loader may log plugin exceptions and continue. */
public final class HeightPreLaunch implements PreLaunchEntrypoint {
    @Override public void onPreLaunch(){HeightProfileGuard.requireProfile();}
}
