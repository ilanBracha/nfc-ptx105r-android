package com.example.wifihce;

import android.content.Intent;
import android.nfc.NfcAdapter;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private TextView mStatusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        mStatusText = findViewById(R.id.statusText);
        checkNfc();
    }

    @Override
    protected void onResume() {
        super.onResume();
        checkNfc();
    }

    private void checkNfc() {
        NfcAdapter adapter = NfcAdapter.getDefaultAdapter(this);
        if (adapter == null) {
            mStatusText.setText("NFC not available on this device.");
            return;
        }
        if (!adapter.isEnabled()) {
            mStatusText.setText("NFC is OFF — tap here to enable it.");
            mStatusText.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_NFC_SETTINGS)));
            return;
        }
        mStatusText.setText(
            "Ready\n\n" +
            "Hold phone near PTX105R / PTX205R reader.\n\n" +
            "WiFi credential will be transmitted:\n" +
            "SSID:     CelenoPublic\n" +
            "Password: Celeno4You\n" +
            "Security: WPA2-Personal\n" +
            "Encryption: AES/TKIP"
        );
        mStatusText.setOnClickListener(null);
    }
}
