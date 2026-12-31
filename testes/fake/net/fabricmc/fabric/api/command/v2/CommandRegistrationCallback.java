package net.fabricmc.fabric.api.command.v2;
import net.minecraft.commands.*;
public interface CommandRegistrationCallback { net.fabricmc.fabric.api.event.Event<CommandRegistrationCallback> EVENT = net.fabricmc.fabric.api.event.Event.novo();
 void register(com.mojang.brigadier.CommandDispatcher<CommandSourceStack> d, CommandBuildContext c, Commands.CommandSelection s); }
