package net.fabricmc.fabric.api.event.lifecycle.v1;
public final class ServerLifecycleEvents { public static final net.fabricmc.fabric.api.event.Event<ServerStopping> SERVER_STOPPING = net.fabricmc.fabric.api.event.Event.novo();
 public interface ServerStopping { void onServerStopping(net.minecraft.server.MinecraftServer s); } }
