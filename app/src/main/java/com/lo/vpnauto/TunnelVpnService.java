package com.lo.vpnauto;
import android.app.*;
import android.content.Intent;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;
import com.jcraft.jsch.*;
import hev.htproxy.TProxyService;
import java.io.File;
import java.io.FileWriter;
import java.util.Properties;
public class TunnelVpnService extends VpnService{
public interface Listener{
void onLog(String s);
void onStatus(boolean c);
}
public static Listener listener;
public static boolean connected;
public static volatile boolean running;
public static long startTime;
private String host,user,pass;
private int port;
private volatile Session session;
private SocksServer socks;
private int tunFd=-1;
private boolean tunStarted=false;
private void log(String s){if(listener!=null)listener.onLog(s);}
private void status(boolean c){
connected=c;
if(listener!=null)listener.onStatus(c);
}
private Notification notif(String text){
NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
if(android.os.Build.VERSION.SDK_INT>=26){
nm.createNotificationChannel(new NotificationChannel("vpn","VPN",NotificationManager.IMPORTANCE_LOW));
}
Notification.Builder b=android.os.Build.VERSION.SDK_INT>=26?
new Notification.Builder(this,"vpn"):new Notification.Builder(this);
return b.setContentTitle("LO TUNNEL PRO")
.setContentText(text)
.setSmallIcon(android.R.drawable.ic_lock_lock)
.setOngoing(true).build();
}
public int onStartCommand(Intent intent,int flags,int startId){
if(intent!=null&&"STOP".equals(intent.getAction())){
running=false;cleanup();stopForeground(true);stopSelf();
return START_NOT_STICKY;
}
if(running)return START_STICKY;
host=intent.getStringExtra("host");
user=intent.getStringExtra("user");
pass=intent.getStringExtra("pass");
port=intent.getIntExtra("port",22);
running=true;
startForeground(1,notif("Connecting - "+host));
new Thread(this::runTunnel).start();
return START_STICKY;
}
private void connectSsh()throws Exception{
JSch j=new JSch();
session=j.getSession(user,host,port);
session.setPassword(pass);
Properties c=new Properties();
c.put("StrictHostKeyChecking","no");
c.put("PreferredAuthentications","password,keyboard-interactive");
c.put("TCPKeepAlive","yes");
session.setConfig(c);
session.setTimeout(30000);
session.setServerAliveInterval(10000);
session.setServerAliveCountMax(3);
session.connect(30000);
log("> SSH terhubung "+host+":"+port);
}
private void startTun()throws Exception{
socks=new SocksServer(()->session);
new Thread(()->{try{socks.start();}catch(Exception e){log("ERROR socks: "+e);}}).start();
Thread.sleep(500);
log("> socks5 lokal jalan 1080");
Builder b=new Builder();
b.setSession("LO TUNNEL PRO");
b.setMtu(8500);
b.addAddress("198.18.0.1",32);
b.addRoute("0.0.0.0",0);
b.addDnsServer("8.8.8.8");
b.addDnsServer("1.1.1.1");
b.addDisallowedApplication(getPackageName());
ParcelFileDescriptor tun=b.establish();
if(tun==null)throw new Exception("VPN ditolak");
tunFd=tun.detachFd();
log("> tun jadi fd="+tunFd);
File cfg=new File(getFilesDir(),"hev.yaml");
FileWriter w=new FileWriter(cfg);
w.write("tunnel:\n  mtu: 8500\n  ipv4: 198.18.0.1\nsocks5:\n  port: 1080\n  address: 127.0.0.1\n  udp: 'udp'\nmisc:\n  task-stack-size: 81920\n");
w.close();
String cfgPath=cfg.getAbsolutePath();
int fd=tunFd;
new Thread(()->{
boolean ok=TProxyService.TProxyStartService(cfgPath,fd);
log("> tun2socks berhenti: "+ok);
}).start();
Thread.sleep(500);
tunStarted=true;
log("> tun2socks jalan");
}
private void runTunnel(){
int attempt=0;
while(running){
attempt++;
try{
log("> connect percobaan "+attempt+" ke "+host+":"+port);
connectSsh();
if(!tunStarted)startTun();
attempt=0;
if(startTime==0)startTime=System.currentTimeMillis();
status(true);
startForeground(1,notif("Connected - "+host));
log("> VPN CONNECTED semua aplikasi lewat SSH");
while(running&&session!=null&&session.isConnected()){
Thread.sleep(1000);
}
if(running)log("> SSH putus, reconnect tanpa bongkar VPN...");
}catch(Throwable e){
log("ERROR: "+e);
}
status(false);
try{if(session!=null)session.disconnect();}catch(Throwable ignored){}
session=null;
if(running){
try{Thread.sleep(2000);}catch(Exception ignored){}
}
}
cleanup();
stopForeground(true);
stopSelf();
}
private void cleanup(){
status(false);startTime=0;tunStarted=false;
try{TProxyService.TProxyStopService();}catch(Throwable ignored){}
try{if(socks!=null)socks.stop();}catch(Throwable ignored){}
try{if(session!=null)session.disconnect();}catch(Throwable ignored){}
session=null;socks=null;
if(tunFd>=0){
try{ParcelFileDescriptor.adoptFd(tunFd).close();}catch(Throwable ignored){}
tunFd=-1;
}
}
public void onDestroy(){running=false;cleanup();super.onDestroy();}
public void onRevoke(){running=false;cleanup();super.onRevoke();}
}