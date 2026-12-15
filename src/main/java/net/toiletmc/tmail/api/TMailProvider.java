package net.toiletmc.tmail.api;

import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;

public final class TMailProvider {
    private TMailProvider() {
    }

    public static TMailApi get() {
        RegisteredServiceProvider<TMailApi> registration = Bukkit.getServicesManager().getRegistration(TMailApi.class);
        return registration == null ? null : registration.getProvider();
    }
}
