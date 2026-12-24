package com.lo.vpnauto;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.TrafficStats;
import android.net.VpnService;
import android.os.Bundle;
import android.os.Handler;
import android.widget.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Locale;
public class MainActivity extends Activity{
private EditText host,user,pass,port;
private TextView status,info,log;
private Button connect;
private Handler handler=new Handler();
private long lastRx,lastTx;
private String pingText="-";
protected void onCreate(Bundle b){
super.onCreate(b);
setContentView(R.layout.activity_main);
host=findViewById(R.id.host);
user=findViewById(R.id.user);
pass=findViewById(R.id.pass);
port=findViewById(R.id.port);
status=findViewById(R.id.status);
info=findViewById(R.id.info);
log=findViewById(R.id.log);
connect=findViewById(R.id.connect);
SharedPreferences p=getSharedPreferences("akun",MODE_PRIVATE);
host.setText(p.getString("host",""));
user.setText(p.getString("user",""));
pass.setText(p.getString("pass",""));
port.setText(p.getString("port","22"));
TunnelVpnService.listener=new TunnelVpnService.Listener(){
public void onLog(String s){
runOnUiThread(()->log.append("\n"+s));
}
public void onStatus(boolean c){
runOnUiThread(()->updateStatus(c));
}
};
connect.setOnClickListener(v->{
if(TunnelVpnService.running){
Intent i=new Intent(this,TunnelVpnService.class);
i.setAction("STOP");
startService(i);
updateStatus(false);
log.append("\n> disconnect");
}else{
save();
Intent vpn=VpnService.prepare(this);
if(vpn!=null)startActivityForResult(vpn,1);
else startTunnel();
}
});
findViewById(R.id.ping).setOnClickListener(v->pingServer());
updateStatus(TunnelVpnService.connected);
lastRx=TrafficStats.getTotalRxBytes();
lastTx=TrafficStats.getTotalTxBytes();
handler.postDelayed(this::tick,1000);
}
private void save(){
getSharedPreferences("akun",MODE_PRIVATE).edit()
.putString("host",host.getText().toString().trim())
.putString("user",user.getText().toString().trim())
.putString("pass",pass.getText().toString())
.putString("port",port.getText().toString().trim())
.apply();
}
protected void onActivityResult(int req,int res,Intent data){
super.onActivityResult(req,res,data);
if(req==1&&res==RESULT_OK)startTunnel();
else log.append("\n> izin VPN ditolak");
}
private void startTunnel(){
Intent i=new Intent(this,TunnelVpnService.class);
i.putExtra("host",host.getText().toString().trim());
i.putExtra("user",user.getText().toString().trim());
i.putExtra("pass",pass.getText().toString());
int pt=22;
try{pt=Integer.parseInt(port.getText().toString().trim());}catch(Exception ignored){}
i.putExtra("port",pt);
startService(i);
connect.setText("DISCONNECT");
status.setText("CONNECTING...");
status.setTextColor(0xFFFACC15);
}
private void updateStatus(boolean c){
status.setText(c?"CONNECTED":"DISCONNECTED");
status.setTextColor(c?0xFF4ADE80:0xFFF87171);
connect.setText(TunnelVpnService.running?"DISCONNECT":"CONNECT");
}
private void pingServer(){
String h=host.getText().toString().trim();
int pt=22;
try{pt=Integer.parseInt(port.getText().toString().trim());}catch(Exception ignored){}
int fpt=pt;
log.append("\n> ping "+h+":"+pt+"...");
new Thread(()->{
try{
long t=System.currentTimeMillis();
Socket s=new Socket();
s.connect(new InetSocketAddress(h,fpt),5000);
s.close();
long ms=System.currentTimeMillis()-t;
pingText=ms+" ms";
runOnUiThread(()->log.append("\n> ping "+ms+" ms"));
}catch(Exception e){
pingText="timeout";
runOnUiThread(()->log.append("\n> ping gagal: "+e.getMessage()));
}
}).start();
}
private void tick(){
long rx=TrafficStats.getTotalRxBytes();
long tx=TrafficStats.getTotalTxBytes();
long drx=Math.max(0,rx-lastRx)/1024;
long dtx=Math.max(0,tx-lastTx)/1024;
lastRx=rx;lastTx=tx;
long sec=TunnelVpnService.connected?
(System.currentTimeMillis()-TunnelVpnService.startTime)/1000:0;
info.setText(String.format(Locale.US,
"%02d:%02d:%02d  •  ↓ %d KB/s  ↑ %d KB/s  •  ping %s",
sec/3600,(sec%3600)/60,sec%60,drx,dtx,pingText));
handler.postDelayed(this::tick,1000);
}
}