package com.apollon.mobile;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.*;

/** Local WebSocket server for Minecraft Bedrock: /connect 127.0.0.1:19131 */
public final class Bridge {
    public static final int PORT = 19131;
    private final Runnable onConnect;
    private final ExecutorService sender = Executors.newSingleThreadExecutor();
    private ServerSocket server;
    private volatile Socket client;

    public Bridge(Runnable onConnect) { this.onConnect = onConnect; }

    public boolean connected() { return client != null; }

    public void start() throws IOException {
        server = new ServerSocket();
        server.setReuseAddress(true);
        server.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), PORT));
        new Thread(() -> {
            while (!server.isClosed()) {
                try (Socket s = server.accept()) {
                    serve(s);
                } catch (Exception ignored) {
                    // the game left or sent something unexpected: wait for the next /connect
                } finally {
                    client = null;
                }
            }
        }, "apollon-bridge").start();
    }

    public void stop() {
        try { if (server != null) server.close(); if (client != null) client.close(); } catch (IOException ignored) {}
        sender.shutdown();
    }

    private void serve(Socket s) throws Exception {
        DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
        String key = null, line;
        while ((line = in.readLine()) != null && !line.isEmpty()) {
            if (line.toLowerCase(java.util.Locale.ROOT).startsWith("sec-websocket-key:")) key = line.substring(18).trim();
        }
        if (key == null) return;
        String accept = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1")
                .digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII)));
        s.getOutputStream().write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                + "Sec-WebSocket-Accept: " + accept + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        client = s;
        onConnect.run();
        while (true) { // read and discard replies; answer pings
            int opcode = in.readUnsignedByte() & 15;
            int second = in.readUnsignedByte();
            long length = second & 127;
            if (length == 126) length = in.readUnsignedShort();
            else if (length == 127) length = in.readLong();
            if (length < 0 || length > 1 << 20) return;
            byte[] mask = new byte[4];
            if ((second & 128) != 0) in.readFully(mask);
            byte[] data = new byte[(int) length];
            in.readFully(data);
            for (int i = 0; i < data.length; i++) data[i] ^= mask[i % 4];
            if (opcode == 8) return;
            if (opcode == 9) frame(s, 10, data);
        }
    }

    private synchronized void frame(Socket s, int opcode, byte[] data) throws IOException {
        DataOutputStream out = new DataOutputStream(s.getOutputStream());
        out.writeByte(128 | opcode);
        if (data.length < 126) out.writeByte(data.length);
        else { out.writeByte(126); out.writeShort(data.length); }
        out.write(data);
        out.flush();
    }

    /** command without the leading slash; it must not contain quotes */
    public void command(String command) {
        Socket s = client;
        if (s == null || sender.isShutdown()) return;
        String json = "{\"header\":{\"version\":1,\"requestId\":\"" + UUID.randomUUID()
                + "\",\"messagePurpose\":\"commandRequest\",\"messageType\":\"commandRequest\"},"
                + "\"body\":{\"version\":1,\"commandLine\":\"" + command + "\",\"origin\":{\"type\":\"player\"}}}";
        sender.execute(() -> {
            try { frame(s, 1, json.getBytes(StandardCharsets.UTF_8)); } catch (IOException ignored) {}
        });
    }
}
