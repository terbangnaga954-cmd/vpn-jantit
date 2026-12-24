package com.lo.vpnauto;
import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.webkit.*;
import android.widget.*;
import com.jcraft.jsch.*;

public class MainActivity extends Activity {
    EditText user, pass, host;
    TextView status;
    WebView web;
    Session session;
    SharedPreferences sp;

    protected void onCreate(Bundle b){
        super.onCreate(b);
        sp = getSharedPreferences("akun", MODE_PRIVATE);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(1); l.setPadding(30,30,30,30);
        TextView t = new TextView(this);
        t.setText("VPN JANTIT AUTO v1.3\nSSH USA Premium");
        t.setTextSize(20);
        host = new EditText(this); host.setHint("Host");
        user = new EditText(this); user.setHint("Username dari VPNJantit");
        pass = new EditText(this); pass.setHint("Password dari VPNJantit");
        host.setText(sp.getString("host","premiusa2.vpnjantit.com"));
        user.setText(sp.getString("user",""));
        pass.setText(sp.getString("pass",""));
        Button daftar = new Button(this); daftar.setText("1. BUAT AKUN GRATIS USA");
        Button simpan = new Button(this); simpan.setText("2. SIMPAN AKUN SAYA");
        Button connect = new Button(this); connect.setText("3. CONNECT SSH");
        Button stop = new Button(this); stop.setText("STOP");
        status = new TextView(this); status.setText("Status: Belum konek");
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.setWebViewClient(new WebViewClient());
        web.setLayoutParams(new LinearLayout.LayoutParams(-1, 900));
        l.addView(t); l.addView(daftar); l.addView(web);
        l.addView(host); l.addView(user); l.addView(pass);
        l.addView(simpan); l.addView(connect); l.addView(stop); l.addView(status);
        ScrollView sv = new ScrollView(this); sv.addView(l);
        setContentView(sv);
        daftar.setOnClickListener(v -> {
            status.setText("Isi username, password, captcha, lalu klik Create");
            web.loadUrl("https://www.vpnjantit.com/create-free-account?type=SSH&server=premiusa2");
        });
        simpan.setOnClickListener(v -> {
            sp.edit().putString("host",host.getText().toString().trim())
                     .putString("user",user.getText().toString().trim())
                     .putString("pass",pass.getText().toString().trim()).apply();
            status.setText("Akun tersimpan. Sekarang klik CONNECT");
        });
        connect.setOnClickListener(v -> connectSSH());
        stop.setOnClickListener(v -> {
            if(session!=null) session.disconnect();
            status.setText("Status: Berhenti");
        });
    }
    void connectSSH(){
        status.setText("Menghubungkan...");
        new Thread(() -> {
            try{
                JSch jsch = new JSch();
                session = jsch.getSession(user.getText().toString().trim(), host.getText().toString().trim(), 22);
                session.setPassword(pass.getText().toString().trim());
                session.setConfig("StrictHostKeyChecking","no");
                session.connect(15000);
                session.setPortForwardingL(1080, "127.0.0.1", 1080);
                runOnUiThread(() -> status.setText("TERHUBUNG! SSH USA aktif\nProxy SOCKS5: 127.0.0.1:1080"));
            }catch(Exception e){
                runOnUiThread(() -> status.setText("Gagal: " + e.getMessage() + "\nAkun mungkin expired, buat akun baru lagi"));
            }
        }).start();
    }
}