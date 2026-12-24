package com.lo.vpnauto;
import android.app.*;
import android.content.Intent;
import android.net.VpnService;
import android.os.*;
import com.jcraft.jsch.*;
import hev.htproxy.TProxyService;
import java.io.*;
import java.util.Properties;
public class TunnelVpnService extends VpnService {
  public interface Listener{void onLog(String s);void onStatus(boolean c);}
  public static Listener listener; public static volatile boolean running=false,connected=false;
  public static volatile long startTime=0;
  private Session session; private SocksServer socks; private int tunFd=-1; private Thread worker;
  private String host,user,pass; private int port=22;
  static void log(String s){if(listener!=null)listener.onLog(s);}
  static void status(boolean c){connected=c;if(listener!=null)listener.onStatus(c);}
  public int onStartCommand(Intent i,int f,int id){
    if(i!=null&&"STOP".equals(i.getAction())){stopAll();return START_NOT_STICKY;}
    if(running)return START_STICKY;
    host=i.getStringExtra("host");user=i.getStringExtra("user");pass=i.getStringExtra("pass");port=i.getIntExtra("port",22);
    running=true;startForeground(1,notif("Connecting..."));
    worker=new Thread(this::runTunnel);worker.setDaemon(true);worker.start();
    return START_STICKY;}
  Notification notif(String t){
    NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
    if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel("vpn","LO Tunnel",NotificationManager.IMPORTANCE_LOW));
    Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"vpn"):new Notification.Builder(this);
    return b.setContentTitle("LO Tunnel Pro").setContentText(t).setSmallIcon(android.R.drawable.ic_lock_lock).build();}
  void runTunnel(){
    try{
      connectSsh();
      socks=new SocksServer(()->session);socks.start();log("> SOCKS5 127.0.0.1:1080 aktif");
      Builder bd=new Builder();bd.setSession("LO Tunnel Pro");bd.setMtu(8500);
      bd.addAddress("198.18.0.1",32);bd.addRoute("0.0.0.0",0);bd.addDnsServer("8.8.8.8");bd.addDnsServer("1.1.1.1");
      try{bd.addDisallowedApplication(getPackageName());}catch(Exception e){}
      ParcelFileDescriptor pfd=bd.establish();
      if(pfd==null)throw new Exception("VPN permission ditolak");
      tunFd=pfd.detachFd();
      File cfg=new File(getFilesDir(),"hev.yml");
      FileWriter w=new FileWriter(cfg);
      w.write("tunnel:\n  mtu: 8500\n  ipv4: 198.18.0.1\nsocks5:\n  port: 1080\n  address: 127.0.0.1\n  udp: 'udp'\nmisc:\n  task-stack-size: 81920\n");
      w.close();
      boolean ok=TProxyService.TProxyStartService(cfg.getAbsolutePath(),tunFd);
      log("> tun2socks start: "+ok);
      if(!ok)throw new Exception("tun2socks gagal start");
      startTime=System.currentTimeMillis();status(true);
      startForeground(1,notif("Connected - "+host));
      log("> VPN CONNECTED 🔑 semua aplikasi lewat SSH");
      while(running){
        Thread.sleep(1000);
}
}catch(Exception e){
if(running)log("Error: "+e.getMessage());
}
status(false);
stopAll();
}
private void log(String s){
if(listener!=null)listener.onLog(s);
}
private void status(boolean c){
connected=c;
if(c)startTime=System.currentTimeMillis();
if(listener!=null)listener.onStatus(c);
}
private void stopAll(){
running=false;connected=false;
try{TProxyService.TProxyStopService();}catch(Exception ignored){}
try{if(session!=null)session.disconnect();}catch(Exception ignored){}
session=null;socks=null;
if(tunFd>=0){
try{ParcelFileDescriptor.adoptFd(tunFd).close();}catch(Exception ignored){}
tunFd=-1;
}
stopForeground(true);
stopSelf();
}
public void onDestroy(){
running=false;stopAll();super.onDestroy();
}
public void onRevoke(){
running=false;stopAll();super.onRevoke();
}
}