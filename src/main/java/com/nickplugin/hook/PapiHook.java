package com.nickplugin.hook;

import com.nickplugin.NickPlugin;

public final class PapiHook {
    private PapiHook() {}

    public static boolean register(NickPlugin plugin) {
        return new NickExpansion(plugin).register();
    }
}
