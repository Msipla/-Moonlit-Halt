package dev.mispla.wayfarer;
public final class LipClock implements net.fabricmc.api.ClientModInitializer {
    @Override public void onInitializeClient(){LandingClock.install();}
}
