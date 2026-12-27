package com.poco.dualboot;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;

public class MainActivity extends Activity {

    private TextView statusText;
    private TextView logText;
    private Button btnRebootAndroid;
    private Button btnRebootPmos;
    private Button btnToggleRearm;
    private Button btnRefresh;
    private volatile boolean busy = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0B1120"));
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, dp(42), pad, dp(28));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("POCO F1 DualBoot");
        title.setTextColor(Color.parseColor("#38BDF8"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Switch OS or reboot Android bypassing the 5s boot menu");
        sub.setTextColor(Color.parseColor("#94A3B8"));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        sub.setPadding(0, dp(4), 0, dp(16));
        root.addView(sub);

        statusText = new TextView(this);
        statusText.setTextColor(Color.parseColor("#E2E8F0"));
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        statusText.setTypeface(Typeface.MONOSPACE);
        statusText.setPadding(dp(14), dp(14), dp(14), dp(14));
        statusText.setBackground(roundedBox("#111827", "#1E293B", 12));
        statusText.setText("Checking root and boot partition...");
        root.addView(statusText, lpMargin(0, 0, 0, 16));

        btnRebootAndroid = makeButton(
                "Reboot to Android (Bypass Menu)",
                "#2563EB",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        confirmAndRun(
                                "Reboot to Android (Bypass Menu)",
                                "This verifies /data/adb/poco-dualboot/android.img, writes it to boot if needed, and reboots straight into Android without showing the 5s menu.",
                                rebootAndroidScript()
                        );
                    }
                });
        root.addView(btnRebootAndroid, lpMargin(0, 0, 0, 10));

        btnRebootPmos = makeButton(
                "Reboot to postmarketOS (Boot Menu)",
                "#059669",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        confirmAndRun(
                                "Reboot to postmarketOS",
                                "This verifies /data/adb/poco-dualboot/selector.img, writes it to boot if needed, and reboots into the 5s boot menu (default: postmarketOS).",
                                rebootPmosScript()
                        );
                    }
                });
        root.addView(btnRebootPmos, lpMargin(0, 0, 0, 10));

        btnToggleRearm = makeButton(
                "Toggle Magisk Auto-Rearm",
                "#334155",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        runAsync("Toggling Magisk auto-rearm...", toggleRearmScript(), true);
                    }
                });
        root.addView(btnToggleRearm, lpMargin(0, 0, 0, 10));

        btnRefresh = makeButton(
                "Refresh Status",
                "#1E293B",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        refreshStatus();
                    }
                });
        root.addView(btnRefresh, lpMargin(0, 0, 0, 16));

        logText = new TextView(this);
        logText.setTextColor(Color.parseColor("#CBD5E1"));
        logText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        logText.setTypeface(Typeface.MONOSPACE);
        logText.setPadding(dp(12), dp(12), dp(12), dp(12));
        logText.setBackground(roundedBox("#0F172A", "#1E293B", 10));
        logText.setText("Ready.");
        root.addView(logText);

        setContentView(scroll);
        refreshStatus();
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private LinearLayout.LayoutParams lpMargin(int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(l), dp(t), dp(r), dp(b));
        return lp;
    }

    private GradientDrawable roundedBox(String fillHex, String strokeHex, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor(fillHex));
        d.setStroke(dp(1), Color.parseColor(strokeHex));
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private Button makeButton(String label, String colorHex, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(14), dp(14), dp(14), dp(14));
        b.setBackground(roundedBox(colorHex, colorHex, 10));
        b.setOnClickListener(listener);
        return b;
    }

    private void setButtonsEnabled(boolean enabled) {
        btnRebootAndroid.setEnabled(enabled);
        btnRebootPmos.setEnabled(enabled);
        btnToggleRearm.setEnabled(enabled);
        btnRefresh.setEnabled(enabled);
    }

    private void confirmAndRun(String title, String msg, final String script) {
        if (busy) return;
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton("Confirm & Reboot", (d, w) -> runAsync("Running...", script, false))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void refreshStatus() {
        runAsync("Checking status...", statusScript(), true);
    }

    private void runAsync(final String initialLog, final String script, final boolean isStatus) {
        if (busy) return;
        busy = true;
        setButtonsEnabled(false);
        logText.setText(initialLog);

        new Thread(new Runnable() {
            @Override
            public void run() {
                final ExecResult res = runRoot(script);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        busy = false;
                        setButtonsEnabled(true);
                        if (isStatus) {
                            if (res.code == 0 && res.output.length() > 0) {
                                statusText.setText(res.output.trim());
                                logText.setText("Status updated.");
                            } else {
                                statusText.setText("Root check failed (code " + res.code + "). Grant Magisk su permission.");
                                logText.setText(res.output.length() > 0 ? res.output : "No output");
                            }
                        } else {
                            logText.setText("Exit " + res.code + ":\n" + res.output);
                            if (res.code == 0) {
                                statusText.setText("Rebooting...");
                            }
                        }
                    }
                });
            }
        }).start();
    }

    private static class ExecResult {
        int code;
        String output;
    }

    private ExecResult runRoot(String script) {
        ExecResult res = new ExecResult();
        StringBuilder sb = new StringBuilder();
        Process p = null;
        try {
            p = Runtime.getRuntime().exec("su");
            DataOutputStream os = new DataOutputStream(p.getOutputStream());
            os.writeBytes(script + "\nexit\n");
            os.flush();

            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            BufferedReader err = new BufferedReader(new InputStreamReader(p.getErrorStream()));
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
            while ((line = err.readLine()) != null) {
                sb.append(line).append('\n');
            }
            res.code = p.waitFor();
        } catch (Exception e) {
            res.code = -1;
            sb.append("Exception: ").append(e.getMessage());
        } finally {
            if (p != null) p.destroy();
        }
        res.output = sb.toString();
        return res;
    }

    private String statusScript() {
        return ""
            + "BASE=/data/adb/poco-dualboot\n"
            + "SVC=/data/adb/service.d/poco-selector-rearm.sh\n"
            + "BOOT=/dev/block/bootdevice/by-name/boot\n"
            + "[ -b \"$BOOT\" ] || BOOT=/dev/block/by-name/boot\n"
            + "fsha() { sha256sum \"$1\" 2>/dev/null | awk '{print $1}'; }\n"
            + "STATE=\"Unknown / Custom\"\n"
            + "if [ -f \"$BASE/android.img\" ]; then\n"
            + "  ASZ=$(wc -c < \"$BASE/android.img\" | tr -d ' ')\n"
            + "  ABLK=$(( (ASZ + 4095) / 4096 ))\n"
            + "  ASHA=$(fsha \"$BASE/android.img\")\n"
            + "  B_A=$(dd if=\"$BOOT\" bs=4096 count=\"$ABLK\" 2>/dev/null | sha256sum | awk '{print $1}')\n"
            + "  [ \"$B_A\" = \"$ASHA\" ] && STATE=\"Android Direct Boot (Menu Bypassed)\"\n"
            + "fi\n"
            + "if [ -f \"$BASE/selector.img\" ]; then\n"
            + "  SSZ=$(wc -c < \"$BASE/selector.img\" | tr -d ' ')\n"
            + "  SBLK=$(( (SSZ + 4095) / 4096 ))\n"
            + "  SSHA=$(fsha \"$BASE/selector.img\")\n"
            + "  B_S=$(dd if=\"$BOOT\" bs=4096 count=\"$SBLK\" 2>/dev/null | sha256sum | awk '{print $1}')\n"
            + "  [ \"$B_S\" = \"$SSHA\" ] && STATE=\"postmarketOS 5s Boot Menu (Armed)\"\n"
            + "fi\n"
            + "REARM=\"Missing\"\n"
            + "if [ -f \"$SVC\" ]; then\n"
            + "  if [ -x \"$SVC\" ]; then REARM=\"Enabled\"; else REARM=\"Disabled\"; fi\n"
            + "fi\n"
            + "echo \"Boot state : $STATE\"\n"
            + "echo \"android.img: $([ -f $BASE/android.img ] && echo OK || echo MISSING)\"\n"
            + "echo \"selector   : $([ -f $BASE/selector.img ] && echo OK || echo MISSING)\"\n"
            + "echo \"Auto-rearm : $REARM\"\n";
    }

    private String flashAndRebootScript(String imgName, String shaName) {
        return ""
            + "set -eu\n"
            + "BASE=/data/adb/poco-dualboot\n"
            + "IMG=\"$BASE/" + imgName + "\"\n"
            + "SHA_FILE=\"$BASE/" + shaName + "\"\n"
            + "BOOT=/dev/block/bootdevice/by-name/boot\n"
            + "[ -b \"$BOOT\" ] || BOOT=/dev/block/by-name/boot\n"
            + "[ \"$(getprop ro.product.device)\" = beryllium ] || { echo 'Wrong device'; exit 1; }\n"
            + "[ -f \"$IMG\" ] || { echo \"Missing $IMG\"; exit 1; }\n"
            + "[ -b \"$BOOT\" ] || { echo \"Missing $BOOT\"; exit 1; }\n"
            + "SZ=$(wc -c < \"$IMG\" | tr -d ' ')\n"
            + "BLKS=$(( (SZ + 4095) / 4096 ))\n"
            + "EXP=$(sha256sum \"$IMG\" | awk '{print $1}')\n"
            + "if [ -f \"$SHA_FILE\" ]; then\n"
            + "  FEXP=$(awk 'NF {print $1; exit}' \"$SHA_FILE\")\n"
            + "  [ \"${#FEXP}\" = 64 ] && [ \"$EXP\" = \"$FEXP\" ] || { echo 'Image checksum mismatch'; exit 1; }\n"
            + "fi\n"
            + "CUR=$(dd if=\"$BOOT\" bs=4096 count=\"$BLKS\" 2>/dev/null | sha256sum | awk '{print $1}')\n"
            + "if [ \"$CUR\" = \"$EXP\" ]; then\n"
            + "  echo 'Boot partition already matches target (0 flash writes). Rebooting...'\n"
            + "else\n"
            + "  echo \"Flashing $IMG ($SZ bytes)...\"\n"
            + "  dd if=\"$IMG\" of=\"$BOOT\" bs=1048576 conv=fsync\n"
            + "  sync\n"
            + "  RB=$(dd if=\"$BOOT\" bs=4096 count=\"$BLKS\" 2>/dev/null | sha256sum | awk '{print $1}')\n"
            + "  [ \"$RB\" = \"$EXP\" ] || { echo 'Read-back checksum mismatch! Reboot aborted.'; exit 2; }\n"
            + "  echo 'Verified read-back OK. Rebooting...'\n"
            + "fi\n"
            + "sync\n"
            + "svc power reboot || /system/bin/reboot\n";
    }

    private String rebootAndroidScript() {
        return flashAndRebootScript("android.img", "android.sha256");
    }

    private String rebootPmosScript() {
        return flashAndRebootScript("selector.img", "selector.sha256");
    }

    private String toggleRearmScript() {
        return ""
            + "SVC=/data/adb/service.d/poco-selector-rearm.sh\n"
            + "[ -f \"$SVC\" ] || { echo 'Missing poco-selector-rearm.sh'; exit 1; }\n"
            + "if [ -x \"$SVC\" ]; then chmod 600 \"$SVC\"; else chmod 700 \"$SVC\"; fi\n"
            + statusScript();
    }
}
