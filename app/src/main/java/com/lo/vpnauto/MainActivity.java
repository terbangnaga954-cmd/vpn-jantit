package com.lo.vpnauto;
import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.TrafficStats;
import android.net.VpnService;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.net.*;
import java.util.Locale;
public class MainActivity extends Activity{
private EditText host,user,pass,port;
private TextView status,info,log;
private Button connect;
private LinearLayout statusCard;
private Handler handler=new Handler();
private long lastRx,lastTx;
private String pingText="-";
private int dp(int v){return (int)(v*getResources().getDisplayMetrics().density);}
private GradientDrawable bg(int color,int radius){
GradientDrawable g=new GradientDrawable();
g.setColor(color);g.setCornerRadius(dp(radius));return g;
}
private TextView tv(String s,int size,int color,boolean bold){
TextView t=new TextView(this);
t.setText(s);t.setTextSize(size);t.setTextColor(color);
if(bold)t.setTypeface(null,Typeface.BOLD);
return t;
}
private EditText et(String hint,boolean password,boolean number){
EditText e=new EditText(this);
e.setHint(hint);e.setTextColor(Color.WHITE);
e.setHintTextColor(0xFF94A3B8);e.setTextSize(15);
e.setBackground(bg(0xFF1E293B,12));
e.setPadding(dp(14),dp(12),dp(14),dp(12));
if(password)e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
if(number)e.setInputType(InputType.TYPE_CLASS_NUMBER);
LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
lp.setMargins(0,dp(8),0,0);e.setLayoutParams(lp);
return e;
}
private Button btn(String s,int color){
Button b=new Button(this);
b.setText(s);b.setTextColor(Color.WHITE);
b.setTypeface(null,Typeface.BOLD);b.setBackground(bg(color,14));
LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
ViewGroup.LayoutParams.MATCH_PARENT,dp(56));
lp.setMargins(0,dp(10),0,0);b.setLayoutParams(lp);
return b;
}
private LinearLayout card(int color){
LinearLayout c=new LinearLayout(this);
c.setOrientation(LinearLayout.VERTICAL);
c.setBackground(bg(color,18));
c.setPadding(dp(16),dp(16),dp(16),dp(16));
LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
lp.setMargins(0,dp(14),0,0);c.setLayoutParams(lp);
return c;
}
protected void onCreate(Bundle b){
super.onCreate(b);
ScrollView scroll=new ScrollView(this);
scroll.setBackgroundColor(0xFF020617);
LinearLayout root=new LinearLayout(this);
root.setOrientation(LinearLayout.VERTICAL);
root.setPadding(dp(18),dp(22),dp(18),dp(22));
scroll.addView(root);setContentView(scroll);
root.addView(tv("🛡 LO TUNNEL PRO",27,Color.WHITE,true));
root.addView(tv("SSH VPN • Auto Reconnect • Tun2Socks",13,0xFF94A3B8,false));
statusCard=card(0xFF7F1D1D);root.addView(statusCard);
status=tv("● DISCONNECTED",21,Color.WHITE,true);statusCard.addView(status);
info=tv("00:00:00  •  ↓ 0 KB/s  ↑ 0 KB/s  •  ping -",13,0xFFE2E8F0,false);
info.setPadding(0,dp(6),0,0);statusCard.addView(info);
LinearLayout c2=card(0xFF111827);root.addView(c2);
c2.addView(tv("AKUN SSH",15,Color.WHITE,true));
host=et("Host / IP server",false,false);
user=et("Username",false,false);
port=et("Port, contoh 22 / 80 / 443",false,true);
pass=et("Password",true,false);
c2.addView(host);c2.addView(user);c2.addView(port);c2.addView(pass);
connect=btn("▶ CONNECT",0xFF16A34A);root.addView(connect);
LinearLayout row=new LinearLayout(this);
Button ping=btn("PING",0xFF2563EB);
Button clear=btn("CLEAR LOG",0xFF334155);
LinearLayout.LayoutParams h1=new LinearLayout.LayoutParams(0,dp(54),1);
h1.setMargins(0,dp(10),dp(5),0);ping.setLayoutParams(h1);
LinearLayout.LayoutParams h2=new LinearLayout.LayoutParams(0,dp(54),1);
h2.setMargins(dp(5),dp(10),0,0);clear.setLayoutParams(h2);
row.addView(ping);row.addView(clear);root.addView(row);
LinearLayout c3=card(0xFF111827);root.addView(c3);
c3.addView(tv("LOG",15,Color.WHITE,true));
log=tv("> siap connect",12,0xFF4ADE80,false);
log.setTypeface(Typeface.MONOSPACE);log.setPadding(0,dp(8),0,0);
c3.addView(log);
SharedPreferences p=getSharedPreferences("akun",MODE_PRIVATE);
host.setText(p.getString("host",""));
user.setText(p.getString("user",""));
pass.setText(p.getString("pass",""));
port.setText(p.getString("port","22"));
TunnelVpnService.listener=new TunnelVpnService.Listener(){
public void onLog(String s){runOnUiThread(()->log.append("\n"+s));}
public void onStatus(boolean c){runOnUiThread(()->updateStatus(c));}
};
connect.setOnClickListener(v->{
if(TunnelVpnService.running){
Intent i=new Intent(this,TunnelVpnService.class);
i.setAction("STOP");startService(i);
updateStatus(false);log.append("\n> disconnect manual");
}else{
if(host.getText().toString().trim().isEmpty()||
user.getText().toString().trim().isEmpty()){
Toast.makeText(this,"Host dan username wajib diisi",Toast.LENGTH_SHORT).show();
return;
}
save();
Intent vpn=VpnService.prepare(this);
if(vpn!=null)startActivityForResult(vpn,1);
else startTunnel();
}
});
ping.setOnClickListener(v->pingServer());
clear.setOnClickListener(v->log.setText("> log dibersihkan"));
log.setOnLongClickListener(v->{
ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
cm.setPrimaryClip(ClipData.newPlainText("log",log.getText()));
Toast.makeText(this,"Log disalin",Toast.LENGTH_SHORT).show();
return true;
});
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
connect.setText("■ DISCONNECT");
status.setText("● CONNECTING...");
statusCard.setBackground(bg(0xFF713F12,18));
}
private void updateStatus(boolean c){
status.setText(c?"● CONNECTED":"● DISCONNECTED");
statusCard.setBackground(bg(c?0xFF14532D:0xFF7F1D1D,18));
connect.setText(TunnelVpnService.running?"■ DISCONNECT":"▶ CONNECT");
}
private void pingServer(){
String h=host.getText().toString().trim();int pt=getPort();
log.append("\n> ping "+h+":"+pt+"...");
new Thread(()->{
try{
long t=System.currentTimeMillis();
Socket s=new Socket();
s.connect(new InetSocketAddress(h,pt),5000);s.close();
long ms=System.currentTimeMillis()-t;pingText=ms+" ms";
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
long sec=TunnelVpnService.connected&&TunnelVpnService.startTime>0?
(System.currentTimeMillis()-TunnelVpnService.startTime)/1000:0;
info.setText(String.format(Locale.US,
"%02d:%02d:%02d  •  ↓ %d KB/s  ↑ %d KB/s  •  ping %s",
sec/3600,(sec%3600)/60,sec%60,drx,dtx,pingText));
handler.postDelayed(this::tick,1000);
}
}