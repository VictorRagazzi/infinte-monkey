package net.minecraft.server;
public class ServerTickRateManager { public int pedido; public boolean requestGameToSprint(int n){ pedido=n; return false; } public boolean isSprinting(){ return pedido>0; }
 public boolean stopSprinting(net.minecraft.commands.CommandSourceStack s){ pedido=0; return true; } }
