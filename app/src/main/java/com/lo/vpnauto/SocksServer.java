package com.lo.vpnauto;
import com.jcraft.jsch.*;
import java.io.*;
import java.net.*;
import java.util.function.Supplier;
public class SocksServer {
  private final Supplier<Session> ssh; private ServerSocket server; private volatile boolean run;
  public SocksServer(Supplier<Session> s){ssh=s;}
  public void start()throws Exception{server=new ServerSocket();server.setReuseAddress(true);server.bind(new InetSocketAddress("127.0.0.1",1080));run=true;
    new Thread(()->{while(run){try{Socket c=server.accept();new Thread(()->handle(c)).start();}catch(Exception e){}}}).start();}
  public void stop(){run=false;try{if(server!=null)server.close();}catch(Exception e){}}
  static byte[] readN(InputStream in,int n)throws Exception{byte[] b=new byte[n];int o=0;while(o<n){int r=in.read(b,o,n-o);if(r<0)throw new EOFException();o+=r;}return b;}
  void handle(Socket c){try{c.setTcpNoDelay(true);InputStream in=c.getInputStream();OutputStream out=c.getOutputStream();
    int ver=in.read();int nm=in.read();readN(in,nm);out.write(new byte[]{5,0});out.flush();
    byte[] h=readN(in,4);int cmd=h[1]&255;int atyp=h[3]&255;String host;
    if(atyp==1){host=InetAddress.getByAddress(readN(in,4)).getHostAddress();}
    else if(atyp==3){int l=in.read();host=new String(readN(in,l),"UTF-8");}
    else if(atyp==4){host=InetAddress.getByAddress(readN(in,16)).getHostAddress();}
    else return;
    byte[] p=readN(in,2);int port=((p[0]&255)<<8)|(p[1]&255);
    if(cmd==3){udp(c,in,out);return;}
    if(cmd!=1){out.write(new byte[]{5,7,0,1,0,0,0,0,0,0});out.flush();return;}
    ChannelDirectTCPIP ch=(ChannelDirectTCPIP)ssh.get().openChannel("direct-tcpip");
    ch.setHost(host);ch.setPort(port);ch.setOrgIPAddress("127.0.0.1");ch.setOrgPort(0);
    InputStream cin=ch.getInputStream();OutputStream cout=ch.getOutputStream();ch.connect(15000);
    out.write(new byte[]{5,0,0,1,127,0,0,1,4,56});out.flush();
    Thread t=new Thread(()->pipe(cin,out));t.setDaemon(true);t.start();
    pipe(in,cout);try{ch.disconnect();}catch(Exception e){}
    }catch(Exception e){}finally{try{c.close();}catch(Exception e){}}}
  void udp(Socket c,InputStream in,OutputStream out)throws Exception{
    DatagramSocket u=new DatagramSocket(0,InetAddress.getByName("127.0.0.1"));
    int up=u.getLocalPort();out.write(new byte[]{5,0,0,1,127,0,0,1,(byte)(up>>8),(byte)up});out.flush();
    Thread t=new Thread(()->{byte[] buf=new byte[65535];while(run&&!u.isClosed()){try{
      DatagramPacket dp=new DatagramPacket(buf,buf.length);u.receive(dp);byte[] d=dp.getData();int len=dp.getLength();
      int atyp=d[3]&255;int off;String host;
      if(atyp==1){host=InetAddress.getByAddress(java.util.Arrays.copyOfRange(d,4,8)).getHostAddress();off=8;}
      else if(atyp==3){int l=d[4]&255;host=new String(d,5,l,"UTF-8");off=5+l;}
      else continue;
      int port=((d[off]&255)<<8)|(d[off+1]&255);off+=2;
      if(port!=53)continue;
      byte[] q=java.util.Arrays.copyOfRange(d,off,len);byte[] hdr=java.util.Arrays.copyOfRange(d,0,off);
      SocketAddress from=dp.getSocketAddress();
      new Thread(()->{try{ChannelDirectTCPIP ch=(ChannelDirectTCPIP)ssh.get().openChannel("direct-tcpip");
        ch.setHost(host);ch.setPort(53);ch.setOrgIPAddress("127.0.0.1");ch.setOrgPort(0);
        InputStream cin=ch.getInputStream();OutputStream cout=ch.getOutputStream();ch.connect(10000);
        cout.write((q.length>>8)&255);cout.write(q.length&255);cout.write(q);cout.flush();
        byte[] lb=readN(cin,2);int rl=((lb[0]&255)<<8)|(lb[1]&255);byte[] resp=readN(cin,rl);
        byte[] pkt=new byte[hdr.length+resp.length];System.arraycopy(hdr,0,pkt,0,hdr.length);
        System.arraycopy(resp,0,pkt,hdr.length,resp.length);
        u.send(new DatagramPacket(pkt,pkt.length,from));ch.disconnect();
      }catch(Exception e){}}).start();
    }catch(Exception e){}}});t.setDaemon(true);t.start();
    try{while(in.read()>=0){}}catch(Exception e){}u.close();}
  static void pipe(InputStream in,OutputStream out){try{byte[] b=new byte[32768];int r;while((r=in.read(b))>0){out.write(b,0,r);out.flush();}}catch(Exception e){}}
}