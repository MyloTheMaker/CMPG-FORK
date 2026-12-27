package net.cpgs.relay;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.URI;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Locale;
import javax.net.ssl.SSLSocketFactory;

final class RelayWebSocket implements Closeable {
   private static final String WEBSOCKET_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
   private static final SecureRandom RANDOM = new SecureRandom();
   private final URI uri;
   private final RelayWebSocket.Listener listener;
   private volatile boolean closed;
   private Socket socket;
   private InputStream in;
   private OutputStream out;

   RelayWebSocket(URI var1, RelayWebSocket.Listener var2) {
      this.uri = var1;
      this.listener = var2;
   }

   void run() {
      try {
         this.connect();
         this.listener.onOpen(this);
         this.readLoop();
      } catch (Throwable var5) {
      } finally {
         this.close();
         this.listener.onClosed();
      }
   }

   synchronized void sendText(String var1) throws IOException {
      if (!this.closed && this.out != null) {
         byte[] var2 = var1.getBytes("UTF-8");
         this.writeFrame(1, var2);
      } else {
         throw new IOException("WebSocket is closed");
      }
   }

   @Override
   public synchronized void close() {
      if (!this.closed) {
         this.closed = true;

         try {
            if (this.out != null) {
               this.writeFrame(8, new byte[0]);
            }
         } catch (Throwable var3) {
         }

         try {
            if (this.socket != null) {
               this.socket.close();
            }
         } catch (IOException var2) {
         }
      }
   }

   private void connect() throws Exception {
      String var1 = this.uri.getScheme();
      String var2 = this.uri.getHost();
      int var3 = this.uri.getPort();
      if (var3 < 0) {
         var3 = "wss".equalsIgnoreCase(var1) ? 443 : 80;
      }

      if ("wss".equalsIgnoreCase(var1)) {
         this.socket = SSLSocketFactory.getDefault().createSocket(var2, var3);
      } else {
         if (!"ws".equalsIgnoreCase(var1)) {
            throw new IOException("Unsupported relay scheme: " + var1);
         }

         this.socket = new Socket(var2, var3);
      }

      this.socket.setSoTimeout(15000);
      this.in = this.socket.getInputStream();
      this.out = this.socket.getOutputStream();
      byte[] var4 = new byte[16];
      RANDOM.nextBytes(var4);
      String var5 = Base64.getEncoder().encodeToString(var4);
      String var6 = this.uri.getRawPath();
      if (var6 == null || var6.isEmpty()) {
         var6 = "/";
      }

      if (this.uri.getRawQuery() != null && !this.uri.getRawQuery().isEmpty()) {
         var6 = var6 + "?" + this.uri.getRawQuery();
      }

      String var7 = "GET "
         + var6
         + " HTTP/1.1\r\nHost: "
         + var2
         + ":"
         + var3
         + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: "
         + var5
         + "\r\nSec-WebSocket-Version: 13\r\nUser-Agent: CPGS-Relay/1.0\r\n\r\n";
      this.out.write(var7.getBytes("ISO-8859-1"));
      this.out.flush();
      String var8 = readLine(this.in);
      if (var8 != null && var8.contains("101")) {
         LinkedHashMap var9 = new LinkedHashMap();

         String var10;
         while ((var10 = readLine(this.in)) != null && var10.length() > 0) {
            int var11 = var10.indexOf(58);
            if (var11 > 0) {
               var9.put(var10.substring(0, var11).trim().toLowerCase(Locale.ROOT), var10.substring(var11 + 1).trim());
            }
         }

         String var12 = (String)var9.get("sec-websocket-accept");
         if (!expectedAccept(var5).equals(var12)) {
            throw new IOException("Relay WebSocket handshake was invalid");
         } else {
            this.socket.setSoTimeout(0);
         }
      } else {
         throw new IOException("Relay rejected WebSocket handshake");
      }
   }

   private void readLoop() throws IOException {
      while (!this.closed) {
         int var1 = this.in.read();
         if (var1 < 0) {
            return;
         }

         int var2 = this.readByte();
         int var3 = var1 & 15;
         boolean var4 = (var2 & 128) != 0;
         long var5 = (long)(var2 & 127);
         if (var5 == 126L) {
            var5 = (long)this.readByte() << 8 | (long)this.readByte();
         } else if (var5 == 127L) {
            var5 = 0L;

            for (int var7 = 0; var7 < 8; var7++) {
               var5 = var5 << 8 | (long)this.readByte();
            }
         }

         if (var5 > 65536L) {
            throw new IOException("Relay frame is too large");
         }

         byte[] var12 = null;
         if (var4) {
            var12 = this.readBytes(4);
         }

         byte[] var8 = this.readBytes((int)var5);
         if (var12 != null) {
            for (int var9 = 0; var9 < var8.length; var9++) {
               var8[var9] ^= var12[var9 % 4];
            }
         }

         if (var3 == 1) {
            this.listener.onMessage(new String(var8, "UTF-8"));
         } else {
            if (var3 == 8) {
               return;
            }

            if (var3 == 9) {
               synchronized (this) {
                  this.writeFrame(10, var8);
               }
            }
         }
      }
   }

   private synchronized void writeFrame(int var1, byte[] var2) throws IOException {
      if (this.out == null) {
         throw new IOException("WebSocket is not open");
      } else {
         ByteArrayOutputStream var3 = new ByteArrayOutputStream(var2.length + 16);
         var3.write(128 | var1 & 15);
         if (var2.length <= 125) {
            var3.write(128 | var2.length);
         } else {
            if (var2.length > 65535) {
               throw new IOException("Relay message is too large");
            }

            var3.write(254);
            var3.write(var2.length >>> 8 & 0xFF);
            var3.write(var2.length & 0xFF);
         }

         byte[] var4 = new byte[4];
         RANDOM.nextBytes(var4);
         var3.write(var4);

         for (int var5 = 0; var5 < var2.length; var5++) {
            var3.write(var2[var5] ^ var4[var5 % 4]);
         }

         this.out.write(var3.toByteArray());
         this.out.flush();
      }
   }

   private int readByte() throws IOException {
      int var1 = this.in.read();
      if (var1 < 0) {
         throw new IOException("Unexpected relay disconnect");
      } else {
         return var1;
      }
   }

   private byte[] readBytes(int var1) throws IOException {
      byte[] var2 = new byte[var1];
      int var3 = 0;

      while (var3 < var1) {
         int var4 = this.in.read(var2, var3, var1 - var3);
         if (var4 < 0) {
            throw new IOException("Unexpected relay disconnect");
         }

         var3 += var4;
      }

      return var2;
   }

   private static String readLine(InputStream var0) throws IOException {
      ByteArrayOutputStream var1 = new ByteArrayOutputStream();
      int var2 = -1;

      int var3;
      while ((var3 = var0.read()) >= 0) {
         if (var2 == 13 && var3 == 10) {
            byte[] var4 = var1.toByteArray();
            return new String(var4, 0, Math.max(0, var4.length - 1), "ISO-8859-1");
         }

         var1.write(var3);
         var2 = var3;
      }

      return null;
   }

   private static String expectedAccept(String var0) throws Exception {
      MessageDigest var1 = MessageDigest.getInstance("SHA-1");
      byte[] var2 = var1.digest((var0 + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes("ISO-8859-1"));
      return Base64.getEncoder().encodeToString(var2);
   }

   interface Listener {
      void onOpen(RelayWebSocket var1);

      void onMessage(String var1);

      void onClosed();
   }
}
