package com.lo.vpnauto;
import android.app.Activity;
import android.content.*;
import android.graphics.Color;
import android.net.VpnService;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;
public class MainActivity extends Activity {
  EditText host,port,user,pass,payload,log; TextView status,timer; Button btn;
  SharedPreferences sp; Handler h=new Handler(Looper.getMainLooper());
  EditText field(LinearLayout p,String hint,String val,boolean pw){
    TextView t=new TextView(this);t.setText(hint);t.setTextColor(Color.parseColor("#8AB4F8"));t.setTextSize(12);p.addView(t);
    EditText e=new EditText(this);e.setText(val);e.setTextColor(Color.WHITE);e.setHintTextColor(Color.GRAY);
    e.setBackgroundColor(Color.parseColor("#1E2433"));e.setPadding(24,18,24,18);
    if(pw)e.setInputType(129);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,4,0,14);e.setLayoutParams(lp);
    p.addView(e);return e;}
  protected void onCreate(Bundle b){super.onCreate(b);sp=getSharedPreferences("cfg",0);
    ScrollView sv=new ScrollView(this);sv.setBackgroundColor(Color.parseColor("#0F1420"));
    LinearLayout p=new LinearLayout(this);p.setOrientation(1);p.setPadding(36,36,36,36);sv.addView(p);
    TextView title=new TextView(this);title.setText("⚡ LO TUNNEL PRO");title.setTextColor(Color.WHITE);
    title.setTextSize(24);title.setGravity(Gravity.CENTER);p.addView(title);
    TextView sub=new TextView(this);sub.setText("SSH VPN • Auto Reconnect • UDP DNS");
    sub.setTextColor(Color.GRAY);sub.setGravity(Gravity.CENTER);sub.setPadding(0,4,0,20);p.addView(sub);
    status=new TextView(this);status.setText("● DISCONNECTED");status.setTextColor(Color.RED);
    status.setTextSize(17);status.setGravity(Gravity.CENTER);p.addView(status);
    timer=new TextView(this);timer.setText("00:00:00");timer.setTextColor(Color.WHITE);
    timer.setTextSize(20);timer.setGravity(Gravity.CENTER);timer.setPadding(0,4,0,18);p.addView(timer);
    host=field(p,"SSH HOST",sp.getString("host","sg-ssh.sshstores.net"),false);
    port=field(p,"PORT",sp.getString("port","22"),false);
    user=field(p,"USERNAME",sp.getString("user",""),false);
    pass=field(p,"PASSWORD",sp.getString("pass",""),true);
    payload=field(p,"PAYLOAD (opsional, untuk update berikutnya)",sp.getString("payload",""),false);
    btn=new Button(this);btn.setText("CONNECT");btn.setTextSize(17);
    btn.setBackgroundColor(Color.parseColor("#1A73E8"));btn.setTextColor(Color.WHITE);
    btn.setPadding(0,28,0,28);p.addView(btn);
    LinearLayout row=new LinearLayout(this);row.setPadding(0,16,0,16);p.addView(row);
    Button imp=new Button(this);imp.setText("IMPORT CONFIG");imp.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
    Button exp=new Button(this);exp.setText("EXPORT CONFIG");exp.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
    row.addView(imp);row.addView(exp);
    TextView lt=new TextView(this);lt.setText("LOG");lt.setTextColor(Color.parseColor("#8AB4F8"));p.addView(lt);
    log=new EditText(this);log.setTextColor(Color.parseColor("#7CFC90"));log.setBackgroundColor(Color.BLACK);
    log.setTextSize(12);log.setGravity(Gravity.TOP);log.setFocusable(false);
    log.setLayoutParams(new LinearLayout.LayoutParams(-1,520));p.addView(log);
    setContentView(sv);
    btn.setOnClickListener(v->{if(TunnelVpnService.running)disconnect();else connect();});
    exp.setOnClickListener(v->{String s=host.getText()+"|"+port.getText()+"|"+user.getText()+"|"+pass.getText();
      ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("cfg",s));
      toast("Config tersalin, tinggal kirim ke temen");});
    imp.setOnClickListener(v->{try{String s=((ClipboardManager)getSystemService(CLIPBOARD_SERVICE))
      .getPrimaryClip().getItemAt(0).getText().toString();String[] a=s.split("\\|");
      host.setText(a[0]);port.setText(a[1]);user.setText(a[2]);pass.setText(a[3]);toast("Config ke-import ✅");
      }catch(Exception e){toast("Clipboard bukan format config");}});
    TunnelVpnService.listener=new TunnelVpnService.Listener(){
      public void onLog(String s){h.post(()->{log.append(s+"\n");log.setSelection(log.getText().length());});}
      public void onStatus(boolean c){h.post(()->refresh());}};
    refresh();tick();
  }
  void tick(){h.postDelayed(()->{if(TunnelVpnService.connected&&TunnelVpnService.startTime>0){
    long s=(System.currentTimeMillis()-TunnelVpnService.startTime)/1000;
    timer.setText(String.format(Locale.US,"%02d:%02d:%02d",s/3600,(s%3600)/60,s%60));}tick();},1000);}
  void refresh(){boolean c=TunnelVpnService.connected,r=TunnelVpnService.running;
    status.setText(c?"● CONNECTED 🔑":r?"● CONNECTING...":"● DISCONNECTED");
    status.setTextColor(c?Color.GREEN:r?Color.YELLOW:Color.RED);
    btn.setText(r?"DISCONNECT":"CONNECT");
    btn.setBackgroundColor(Color.parseColor(r?"#C62828":"#1A73E8"));
    if(!r)timer.setText("00:00:00");}
  void save(){sp.edit().putString("host",host.getText().toString().trim())
    .putString("port",port.getText().toString().trim()).putString("user",user.getText().toString().trim())
    .putString("pass",pass.getText().toString()).putString("payload",payload.getText().toString()).apply();}
  void connect(){save();
    if(user.getText().toString().trim().isEmpty()||pass.getText().toString().isEmpty()){
      toast("Isi username & password dulu");return;}
    Intent prep=VpnService.prepare(this);
    if(prep!=null)startActivityForResult(prep,1);else startVpn();}
  protected void onActivityResult(int q,int r,Intent d){
    if(q==1&&r==RESULT_OK)startVpn();else if(q==1)toast("Izin VPN ditolak");}
  void startVpn(){Intent i=new Intent(this,TunnelVpnService.class);
    i.putExtra("host",host.getText().toString().trim());
    i.putExtra("port",Integer.parseInt(port.getText().toString().trim()));
    i.putExtra("user",user.getText().toString().trim());
    i.putExtra("pass",pass.getText().toString());
    if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);
    h.postDelayed(this::refresh,500);}
  void disconnect(){Intent i=new Intent(this,TunnelVpnService.class);i.setAction("STOP");startService(i);
    h.postDelayed(this::refresh,500);}
  void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
  protected void onResume(){super.onResume();refresh();}
}