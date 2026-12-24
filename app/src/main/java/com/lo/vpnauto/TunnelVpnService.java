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
private Thread worker;
private Session session;
private SocksServer socks;
private int tunFd=-1;
private void log(String s){
if(listener!=null)listener.onLog(s);
}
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
return b.setContentTitle("vpn-jantit")
.setContentText(text)
.setSmallIcon(android.R.drawable.ic_lock_lock)
.setOngoing(true).build();
}
public int onStartCommand(Intent intent,int flags,int startId){
if(intent!=null&&"STOP".equals(intent.getAction())){
running=false;stopAll();return START_NOT_STICKY;
}
host=intent.getStringExtra("host");
user=intent.getStringExtra("user");
pass=intent.getStringExtra("pass");
port=intent.getIntExtra("port",22);
running=true;
startForeground(1,notif("Connecting - "+host));
worker=new Thread(this::runTunnel);
worker.start();
return START_STICKY;
}
private void connectSsh()throws Exception{
JSch j=new JSch();
session=j.getSession(user,host,port);
session.setPassword(pass);
Properties c=new Properties();
c.put("StrictHostKeyChecking","no");
c.put("PreferredAuthentications","password");
session.setConfig(c);
session.setTimeout(30000);
session.connect(30000);
log("> SSH terhubung "+host+":"+port);
}
private void runTunnel(){
try{
connectSsh();
socks=new SocksServer(()->session);
socks.start();
Builder b=new Builder();
b.setSession("vpn-jantit");
b.setMtu(8500);
b.addAddress("198.18.0.1",32);
b.addRoute("0.0.0.0",0);
b.addDnsServer("8.8.8.8");
b.addDisallowedApplication(getPackageName());
ParcelFileDescriptor tun=b.establish();
if(tun==null)throw new Exception("VPN ditolak");
tunFd=tun.detachFd();
File cfg=new File(getFilesDir(),"hev.yaml");
FileWriter w=new FileWriter(cfg);
w.write("tunnel:\n  mtu: 8500\n  ipv4: 198.18.0.1\nsocks5:\n  port: 1080\n  address: 127.0.0.1\n  udp: 'udp'\nmisc:\n  task-stack-size: 81920\n");
w.close();
boolean ok=TProxyService.TProxyStartService(cfg.getAbsolutePath(),tunFd);
log("> tun2socks start: "+ok);
if(!ok)throw new Exception("tun2socks gagal start");
startTime=System.currentTimeMillis();status(true);
startForeground(1,notif("Connected - "+host));
log("> VPN CONNECTED semua aplikasi lewat SSH");
while(running){
Thread.sleep(1000);
}
}catch(Exception e){
if(running)log("Error: "+e.getMessage());
}
status(false);
stopAll();
}
private void stopAll(){
running=false;connected=false;
try{TProxyService.TProxyStopService();}catch(Exception ignored){}
try{if(socks!=null)socks.stop();}catch(Exception ignored){}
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