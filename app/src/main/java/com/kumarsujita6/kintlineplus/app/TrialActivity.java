// SPDX-License-Identifier: Apache-2.0
package com.kumarsujita6.kintlineplus.app;

import android.app.Activity;
import android.os.*;
import android.widget.*;

import com.kumarsujita6.kintlineplus.shared.*;

import java.io.*;
import java.net.*;
import java.util.concurrent.*;

public final class TrialActivity extends Activity {
    final ExecutorService io = Executors.newSingleThreadExecutor();
    final Handler main = new Handler(Looper.getMainLooper());
    Button keep;
    TextView status;
    Conf candidate;
    long end;
    boolean closing;

    int send(byte command) throws IOException {
        try (Socket s = LocalEngine.connect(candidate, Proto.TRIAL_HELLO)) {
            s.setSoTimeout(1400);
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            out.writeByte(command);
            out.flush();
            return s.getInputStream().read();
        }
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        Ui.apply(this);
        candidate = Conf.load(new File(Settings.dir(this), "candidate"));
        LinearLayout layout = Ui.column(this);
        int p = Ui.dp(this, 18);
        layout.setPadding(p, p, p, p);
        layout.setGravity(android.view.Gravity.CENTER);
        status = Ui.body(this, "Applying preview…");
        layout.addView(status);
        keep = new Button(this);
        keep.setText("Keep this display");
        keep.setEnabled(false);
        layout.addView(keep);
        keep.setOnClickListener(v -> done(Proto.KEEP));
        Button undo = new Button(this);
        undo.setText("Restore previous display");
        undo.setOnClickListener(v -> done(Proto.REVERT));
        layout.addView(undo);
        setContentView(layout);
        end = SystemClock.elapsedRealtime() + candidate.layout.rollback * 1000L;
        io.execute(
                () -> {
                    try {
                        send(Proto.PREVIEW);
                        main.post(this::tick);
                    } catch (IOException e) {
                        main.post(
                                () ->
                                        status.setText(
                                                "Engine unavailable. Your draft is saved. Start the"
                                                    + " engine from the dashboard, then retry."));
                    }
                });
    }

    void tick() {
        if (closing || isFinishing() || isDestroyed()) return;
        long seconds = (end - SystemClock.elapsedRealtime() + 999) / 1000;
        if (seconds <= 0) {
            done(Proto.REVERT);
            return;
        }
        io.execute(
                () -> {
                    int active = 0;
                    try {
                        active = send((byte) '?');
                    } catch (IOException ignored) {
                    }
                    final boolean ok = active == 1;
                    main.post(
                            () -> {
                                if (closing || isDestroyed()) return;
                                keep.setEnabled(ok);
                                status.setText(
                                        (ok
                                                        ? "Touch the edges before keeping this"
                                                              + " display."
                                                        : "Waiting for the engine to apply the"
                                                              + " preview.")
                                                + "\nAutomatic restore in "
                                                + seconds
                                                + " seconds.");
                                main.postDelayed(this::tick, 450);
                            });
                });
    }

    void done(byte command) {
        if (closing) return;
        closing = true;
        keep.setEnabled(false);
        io.execute(
                () -> {
                    boolean confirmed = false;
                    try {
                        send(command);
                        if (command == Proto.KEEP) {
                            for (int i = 0; i < 20; i++) {
                                if (send((byte) '?') == 2) {
                                    confirmed = true;
                                    break;
                                }
                                SystemClock.sleep(100);
                            }
                        }
                    } catch (IOException ignored) {
                    }
                    final boolean saved = confirmed;
                    main.post(
                            () -> {
                                if (command == Proto.KEEP && saved) {
                                    ProfilesActivity.confirmed(this,getIntent().getStringExtra("profile"));
                                    new File(BoundaryActivity.draftDir(this), Conf.FILE).delete();
                                    Toast.makeText(
                                                    this,
                                                    "Display calibration saved",
                                                    Toast.LENGTH_SHORT)
                                            .show();
                                } else if (command == Proto.KEEP)
                                    Toast.makeText(
                                                    this,
                                                    "Could not confirm the saved configuration."
                                                        + " Check the dashboard.",
                                                    Toast.LENGTH_LONG)
                                            .show();
                                finish();
                            });
                });
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacksAndMessages(null);
        io.shutdown();
        super.onDestroy();
    }
}
