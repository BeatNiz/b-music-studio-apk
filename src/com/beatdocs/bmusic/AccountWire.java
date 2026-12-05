package com.beatdocs.bmusic;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.net.ssl.*;
import javax.security.auth.x500.X500Principal;
import org.json.*;

final class AccountWire implements Closeable {
    static final int MAX_BLOCK=131072;
    final SSLSocket socket;
    final DataInputStream in;
    final DataOutputStream out;
    AccountWire(SSLSocket socket)throws IOException{
        this.socket=socket;socket.setSoTimeout(15000);socket.setTcpNoDelay(true);
        in=new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        out=new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
    }
    static String encode(byte[] bytes){return Base64.encodeToString(bytes,Base64.NO_WRAP|Base64.URL_SAFE|Base64.NO_PADDING);}
    static String nonce(){byte[] n=new byte[24];new SecureRandom().nextBytes(n);return encode(n);}
    static String mac(String key,String value)throws GeneralSecurityException{
        Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.US_ASCII),"HmacSHA256"));
        return encode(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
    }
    static boolean equal(String a,String b){return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8),b.getBytes(StandardCharsets.UTF_8));}
    static final class Identity {
        final String fingerprint;final SSLServerSocketFactory factory;
        Identity()throws Exception{
            String alias="bms-local-link-v1";KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
            if(!ks.containsAlias(alias)){
                KeyPairGenerator gen=KeyPairGenerator.getInstance("EC","AndroidKeyStore");
                gen.initialize(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_SIGN|KeyProperties.PURPOSE_VERIFY)
                    .setAlgorithmParameterSpec(new java.security.spec.ECGenParameterSpec("secp256r1")).setDigests(KeyProperties.DIGEST_NONE,KeyProperties.DIGEST_SHA256,KeyProperties.DIGEST_SHA384,KeyProperties.DIGEST_SHA512)
                    .setCertificateSubject(new X500Principal("CN=BMS local")).setCertificateNotAfter(new Date(System.currentTimeMillis()+315360000000L)).build());gen.generateKeyPair();
            }
            X509Certificate cert=(X509Certificate)ks.getCertificate(alias);
            fingerprint=encode(MessageDigest.getInstance("SHA-256").digest(cert.getEncoded()));
            PrivateKey key=(PrivateKey)ks.getKey(alias,null);
            X509KeyManager km=new X509KeyManager(){
                public String[] getClientAliases(String t,java.security.Principal[] p){return null;}
                public String chooseClientAlias(String[] t,java.security.Principal[] p,Socket s){return null;}
                public String[] getServerAliases(String t,java.security.Principal[] p){return "EC".equals(t)?new String[]{alias}:null;}
                public String chooseServerAlias(String t,java.security.Principal[] p,Socket s){return "EC".equals(t)?alias:null;}
                public PrivateKey getPrivateKey(String a){return alias.equals(a)?key:null;}
                public X509Certificate[] getCertificateChain(String a){return alias.equals(a)?new X509Certificate[]{cert}:null;}
            };
            SSLContext tls=SSLContext.getInstance("TLS");tls.init(new KeyManager[]{km},null,null);factory=tls.getServerSocketFactory();
        }
    }
    static AccountWire connect(Socket plain,InetSocketAddress addr,String pin,String key,String session)throws Exception{
        try{
            plain.connect(addr,7000);
            X509TrustManager trusted=new X509TrustManager(){
                public X509Certificate[] getAcceptedIssuers(){return new X509Certificate[0];}
                public void checkClientTrusted(X509Certificate[] chain,String auth)throws CertificateException{throw new CertificateException();}
                public void checkServerTrusted(X509Certificate[] chain,String auth)throws CertificateException{
                    try{if(chain.length==0||!equal(pin,encode(MessageDigest.getInstance("SHA-256").digest(chain[0].getEncoded()))))throw new CertificateException("Identidad del emisor incorrecta.");}
                    catch(NoSuchAlgorithmException e){throw new CertificateException(e);}
                }
            };
            SSLContext tls=SSLContext.getInstance("TLS");tls.init(null,new TrustManager[]{trusted},null);
            SSLSocket s=(SSLSocket)tls.getSocketFactory().createSocket(plain,addr.getAddress().getHostAddress(),addr.getPort(),true);
            AccountWire w=new AccountWire(s);s.startHandshake();String challenge=w.in.readUTF();
            w.out.writeUTF(mac(key,"login|"+session+"|"+pin+"|"+challenge));w.out.flush();
            if(!w.in.readBoolean())throw new IOException("La cuenta no coincide.");return w;
        }catch(Exception e){plain.close();throw e;}
    }
    void authenticate(String key,String session,String pin)throws Exception{
        socket.startHandshake();String challenge=nonce();out.writeUTF(challenge);out.flush();
        boolean ok=equal(in.readUTF(),mac(key,"login|"+session+"|"+pin+"|"+challenge));out.writeBoolean(ok);out.flush();
        if(!ok)throw new IOException("Cuenta desconocida.");
    }
    synchronized void send(JSONObject json)throws IOException{
        byte[] data=json.toString().getBytes(StandardCharsets.UTF_8);
        if(data.length>8*1024*1024)throw new IOException("El catálogo supera el tamaño admitido.");
        out.writeInt(data.length);out.write(data);out.flush();
    }
    JSONObject read()throws Exception{
        int n=in.readInt();if(n<1||n>8*1024*1024)throw new IOException("Mensaje no válido.");
        byte[] data=new byte[n];in.readFully(data);return new JSONObject(new String(data,StandardCharsets.UTF_8));
    }
    public void close(){try{socket.close();}catch(IOException ignored){}}
}
