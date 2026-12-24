package com.lo.vpnauto;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.TrafficStats;
import android.net.VpnService;
import android.os.Bundle;
import android.os.Handler;
import android.text.InputType;
import android.view.ViewGroup;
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
private TextView tv(String s,int size,int color,boolean bold){
TextView t=new TextView(this);
t.setText(s);t.setTextSize(size);t.setTextColor(color);
if(bold)t.setTypeface(null,android.graphics.Typeface.BOLD);
return t;
}
private EditText et(String hint,boolean password,boolean number){
EditText e=new EditText(this);
e.setHint(hint);e.setTextColor(Color.WHITE);
e.setHintTextColor(0xFF64748B);
if(password)e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
if(number)e.setInputType(InputType.TYPE_CLASS_NUMBER);
e.setLayoutParams(new LinearLayout.LayoutParams(
ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
return e;
}
protected void onCreate(Bundle b){
super.onCreate(b);
ScrollView scroll=new ScrollView(this);
scroll.setBackgroundColor(0xFF0F172A);
LinearLayout root=new LinearLayout(this);
root.setOrientation(LinearLayout.VERTICAL);
root.setPadding(50,50,50,50);
scroll.addView(root);
setContentView(scroll);
root.addView(tv("LO TUNNEL",28,Color.WHITE,true));
status=tv("DISCONNECTED",16,0xFFF87171,true);
root.addView(status);
info=tv("00:00:00  •  ↓ 0 KB/s  ↑ 0 KB/s  •  ping -",13,0xFF94A3B8,false);
root.addView(info);
host=et("Host / IP server",false,false);
user=et("Username",false,false);
port=et("Port",false,true);
pass=et("Password",true,false);
root.addView(host);root.addView(user);
root.addView(port);root.addView(pass);
connect=new Button(this);
connect.setText("CONNECT");
root.addView(connect);
Button ping=new Button(this);
ping.setText("PING SERVER");
root.addView(ping);
root.addView(tv("LOG",15,Color.WHITE,true));
log=tv("> siap",12,0xFF4ADE80,false);
log.setTypeface(android.graphics.Typeface.MONOSPACE);
root.addView(log);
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
i.setAction("STOP");startService(i);
updateStatus(false);log.append("\n> disconnect");
}else{
save();
Intent vpn=VpnService.prepare(this);
if(vpn!=null)startActivityForResult(vpn,1);
else startTunnel();
}
});
ping.setOnClickListener(v->pingServer());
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
.putString("port",port.getText().toString().trim()).apply();
}
protected void onActivityResult(int req,int res,Intent data){
super.onActivityResult(req,res,data);
if(req==1&&res==RESULT_OK)startTunnel();
else log.append("\n> izin VPN ditolak");
}
private int getPort(){
try{return Integer.parseInt(port.getText().toString().trim());}
catch(Exception e){return 22;}
}
private void startTunnel(){
Intent i=new Intent(this,TunnelVpnService.class);
i.putExtra("host",host.getText().toString().trim());
i.putExtra("user",user.getText().toString().trim());
i.putExtra("pass",pass.getText().toString());
i.putExtra("port",getPort());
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
int pt=getPort();
log.append("\n> ping "+h+":"+pt+"...");
new Thread(()->{
try{
long t=System.currentTimeMillis();
Socket s=new Socket();
s.connect(new InetSocketAddress(h,pt),5000);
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