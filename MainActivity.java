package demo.focusreader;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

public class MainActivity extends Activity {
    private static final UUID SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private LinearLayout root;
    private TextView log;
    private volatile boolean busy;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 96, 32, 32);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, 1);
        else showDevices();
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        showDevices();
    }

    private void showDevices() {
        root.removeAllViews();
        log = new TextView(this);
        log.setTextSize(18);
        log.setText("Включите зажигание и выберите адаптер.\n");
        root.addView(log);
        try {
            BluetoothAdapter bt = BluetoothAdapter.getDefaultAdapter();
            if (bt == null || !bt.isEnabled()) {
                log.append("Включите Bluetooth и перезапустите приложение.\n");
                return;
            }
            for (BluetoothDevice d : bt.getBondedDevices()) {
                Button btn = new Button(this);
                btn.setText(d.getName() + "\n" + d.getAddress());
                btn.setOnClickListener(v -> {
                    if (busy) return;
                    busy = true;
                    new Thread(() -> read(d)).start();
                });
                root.addView(btn);
            }
        } catch (SecurityException e) {
            log.append("Разрешите доступ к устройствам поблизости в настройках.\n");
        }
    }

    private void say(String s) { runOnUiThread(() -> log.append(s + "\n")); }

    private void read(BluetoothDevice d) {
        say("Подключение...");
        try (BluetoothSocket s = d.createRfcommSocketToServiceRecord(SPP)) {
            s.connect();
            InputStream in = s.getInputStream();
            OutputStream out = s.getOutputStream();
            for (String c : new String[]{"ATZ", "ATE0", "ATL0", "ATH0", "ATSP6"}) cmd(in, out, c);
            say("Напряжение: " + cmd(in, out, "ATRV").trim());
            cmd(in, out, "ATSH7E0");   // только блок двигателя
            say("VIN: " + Obd.vin(cmd(in, out, "0902")));
            say("Ошибки двигателя: " + Obd.dtc(cmd(in, out, "03")));
        } catch (Exception e) {
            say("Не получилось: " + e.getMessage());
        } finally {
            busy = false;
        }
    }

    /** Отправляет команду и ждёт приглашение '>', не дольше 8 секунд. */
    private String cmd(InputStream in, OutputStream out, String c)
            throws IOException, InterruptedException {
        out.write((c + "\r").getBytes("US-ASCII"));
        out.flush();
        StringBuilder r = new StringBuilder();
        long end = System.currentTimeMillis() + 8000;
        while (System.currentTimeMillis() < end) {
            if (in.available() == 0) { Thread.sleep(20); continue; }
            int ch = in.read();
            if (ch < 0) break;
            if (ch == '>') return r.toString();
            r.append((char) ch);
        }
        throw new IOException("адаптер не отвечает на " + c);
    }
}
