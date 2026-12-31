package net.fabricmc.fabric.api.event;
public abstract class Event<T> { public abstract void register(T l); public java.util.List<T> l=new java.util.ArrayList<>(); public static <T> Event<T> novo(){ return new Event<T>(){ public void register(T x){ l.add(x);} }; } }
