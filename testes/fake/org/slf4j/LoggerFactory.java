package org.slf4j;
public class LoggerFactory { public static Logger getLogger(String n){ return new Logger(){ public void info(String s){ System.out.println("  log> "+s); } public void warn(String s){ System.out.println("  log! "+s); } }; } }
