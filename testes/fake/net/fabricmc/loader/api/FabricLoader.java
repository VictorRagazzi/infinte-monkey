package net.fabricmc.loader.api;
import java.nio.file.Path;
public interface FabricLoader { static FabricLoader getInstance(){ return new FabricLoader(){ public Path getGameDir(){return Path.of("/tmp/fakegame");} public Path getConfigDir(){return Path.of("/tmp/fakegame/config");} }; } Path getGameDir(); Path getConfigDir(); }
