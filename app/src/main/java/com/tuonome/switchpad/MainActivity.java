package com.tuonome.switchpad;

import android.content.Intent;
import android.graphics.Color;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.Formatter;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class MainActivity extends AppCompatActivity {

    private ServerSocket serverSocket;
    private boolean isRunning = true;
    private byte[] htmlBytes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        htmlBytes = loadAssetBytes("index.html");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#111118"));
        root.setPadding(48, 48, 48, 48);

        TextView title = new TextView(this);
        title.setText("Pad di Irene — Ricevitore Tablet \u265F");
        title.setTextColor(Color.parseColor("#00E5FF"));
        title.setTextSize(22f);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        String ip = getLocalIpAddress();
        TextView urlText = new TextView(this);
        urlText.setText("\n1. Attiva il Servizio Accessibilità qui sotto\n2. Apri Safari sull'iPhone e vai su:\n\nhttp://" + ip + ":8080\n");
        urlText.setTextColor(Color.WHITE);
        urlText.setTextSize(17f);
        urlText.setGravity(Gravity.CENTER);
        root.addView(urlText);

        Button accBtn = new Button(this);
        accBtn.setText("Apri Impostazioni Accessibilità");
        accBtn.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        root.addView(accBtn);

        setContentView(root);
        startHttpServer();
    }

    private void startHttpServer() {
        new Thread(() -> {
            try {
                serverSocket = new ServerSocket(8080);
                while (isRunning) {
                    Socket client = serverSocket.accept();
                    handleClient(client);
                }
            } catch (Exception ignored) {}
        }).start();
    }

    private void handleClient(Socket client) {
        new Thread(() -> {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(client.getInputStream()));
                 OutputStream out = client.getOutputStream()) {
                String line = in.readLine();
                if (line == null) return;

                if (line.startsWith("GET /ping")) {
                    writeResponse(out, "200 OK", "text/plain", "ok".getBytes(StandardCharsets.UTF_8));
                } else if (line.startsWith("GET /cmd?")) {
                    String query = line.split(" ")[1].substring(5);
                    parseCommand(query);
                    writeResponse(out, "200 OK", "text/plain", "ok".getBytes(StandardCharsets.UTF_8));
                } else {
                    writeResponse(out, "200 OK", "text/html; charset=UTF-8", htmlBytes);
                }
            } catch (Exception ignored) {
            } finally {
                try { client.close(); } catch (Exception ignored) {}
            }
        }).start();
    }

    private void parseCommand(String query) {
        PadAccessibilityService svc = PadAccessibilityService.instance;
        if (svc == null) return;

        String btnKey = null;
        boolean pressed = false;
        Float lx = null, ly = null, rx = null, ry = null;

        for (String param : query.split("&")) {
            String[] kv = param.split("=");
            if (kv.length != 2) continue;
            switch (kv[0]) {
                case "b":  btnKey = kv[1]; break;
                case "s":  pressed = "1".equals(kv[1]); break;
                case "lx": lx = Float.parseFloat(kv[1]); break;
                case "ly": ly = Float.parseFloat(kv[1]); break;
                case "rx": rx = Float.parseFloat(kv[1]); break;
                case "ry": ry = Float.parseFloat(kv[1]); break;
            }
        }

        if (btnKey != null) {
            svc.handleButton(btnKey, pressed);
        }
        if (lx != null && ly != null) {
            svc.handleStick(true, lx, ly);
        }
        if (rx != null && ry != null) {
            svc.handleStick(false, rx, ry);
        }
    }

    private void writeResponse(OutputStream out, String status, String contentType, byte[] body) throws Exception {
        String headers = "HTTP/1.1 " + status + "\r\n" +
                         "Content-Type: " + contentType + "\r\n" +
                         "Content-Length: " + body.length + "\r\n" +
                         "Connection: close\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.UTF_8));
        out.write(body);
        out.flush();
    }

    private byte[] loadAssetBytes(String filename) {
        try (InputStream is = getAssets().open(filename);
             ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            byte[] data = new byte[4096];
            int n;
            while ((n = is.read(data)) != -1) buffer.write(data, 0, n);
            return buffer.toByteArray();
        } catch (Exception e) {
            return "<h1>Errore caricamento index.html</h1>".getBytes(StandardCharsets.UTF_8);
        }
    }

    @SuppressWarnings("deprecation")
    private String getLocalIpAddress() {
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            return Formatter.formatIpAddress(wm.getConnectionInfo().getIpAddress());
        } catch (Exception e) {
            return "192.168.1.X";
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        isRunning = false;
        try { if (serverSocket != null) serverSocket.close(); } catch (Exception ignored) {}
    }
}


