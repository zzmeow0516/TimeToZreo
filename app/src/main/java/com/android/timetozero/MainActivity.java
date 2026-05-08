package com.android.timetozero;

import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import android.util.Log;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {

    private String TAG = "zzmeow";

    private enum State { IDLE, RUNNING, PAUSED }

    private static final int MAX_NUMBER = 99;

    private TextView tvCountdown;
    private ProgressBar progressBar;
    private EditText etSeconds;
    private Button btnStart;
    private Button btnReset;

    private State state = State.IDLE;
    private int totalSeconds = 0;
    private int currentSecond = 0;
    private Handler handler = new Handler(Looper.getMainLooper());

    private SoundPool soundPool;
    private final int[] soundIds = new int[MAX_NUMBER + 1];
    private boolean soundsLoaded = false;
    private int loadedCount = 0;

    private Runnable waitRunnable = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvCountdown = findViewById(R.id.tvCountdown);
        progressBar = findViewById(R.id.progressBar);
        etSeconds = findViewById(R.id.etSeconds);
        btnStart = findViewById(R.id.btnStart);
        btnReset = findViewById(R.id.btnReset);

        btnStart.setOnClickListener(v -> onStartClicked());
        btnReset.setOnClickListener(v -> onResetClicked());

        initSoundPool();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (state == State.RUNNING) {
            if (soundPool != null) {
                state = State.PAUSED;
                handler.removeCallbacks(tickRunnable);
                btnStart.setText("go on?");
                soundPool.autoPause();
            }
        }
    }

    private void initSoundPool() {
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build();

        soundPool = new SoundPool.Builder()
                .setMaxStreams(1)
                .setAudioAttributes(attrs)
                .build();

        soundPool.setOnLoadCompleteListener((sp, sampleId, status) -> {
            if (status == 0) {
                loadedCount++;
            }
            if (loadedCount >= MAX_NUMBER + 1) {
                soundsLoaded = true;
            }
        });

        for (int i = 0; i <= MAX_NUMBER; i++) {
            int resId = getResources().getIdentifier("n" + i, "raw", getPackageName());
            if (resId != 0) {
                soundIds[i] = soundPool.load(this, resId, 1);
            } else {
                // Resource missing, count as loaded to avoid blocking forever
                loadedCount++;
            }
        }
        if (loadedCount >= MAX_NUMBER + 1) {
            soundsLoaded = true;
        }
    }

    private void playNumber(int number) {
        if (number < 0 || number > MAX_NUMBER) return;
        if (soundIds[number] == 0) return;
        soundPool.play(soundIds[number], 1.0f, 1.0f, 0, 0, 1.0f);
    }

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (state != State.RUNNING) return;

            tvCountdown.setText(String.valueOf(currentSecond));
            int progress = totalSeconds == 0 ? 0 : (totalSeconds - currentSecond) * 100 / totalSeconds;
            progressBar.setProgress(progress);

            playNumber(currentSecond);

            if (currentSecond <= 0) {
                state = State.IDLE;
                btnStart.setText("开始");
                etSeconds.setEnabled(true);
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                return;
            }

            currentSecond--;
            handler.postDelayed(this, 1000);
        }
    };

    private void onStartClicked() {
        if (state == State.IDLE) {
            String input = etSeconds.getText().toString().trim();
            if (input.isEmpty()) {
                Toast.makeText(this, "请输入秒数", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                totalSeconds = Integer.parseInt(input);
            } catch (NumberFormatException e) {
                Toast.makeText(this, "请输入有效数字", Toast.LENGTH_SHORT).show();
                return;
            }
            if (totalSeconds <= 0) {
                Toast.makeText(this, "秒数必须大于0", Toast.LENGTH_SHORT).show();
                return;
            }
            if (totalSeconds > MAX_NUMBER) {
                Toast.makeText(this, "最大支持" + MAX_NUMBER + "秒", Toast.LENGTH_SHORT).show();
                return;
            }

            if (!soundsLoaded) {
                Toast.makeText(this, "音频加载中，请稍后重试", Toast.LENGTH_SHORT).show();
                waitForSoundsAndStart(totalSeconds);
                return;
            }

            beginCountdown(totalSeconds);

        } else if (state == State.RUNNING) {
            state = State.PAUSED;
            handler.removeCallbacks(tickRunnable);
            btnStart.setText("继续");
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        } else if (state == State.PAUSED) {
            state = State.RUNNING;
            btnStart.setText("暂停");
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            handler.post(tickRunnable);
        }
    }

    private void waitForSoundsAndStart(int seconds) {
        btnStart.setEnabled(false);
        waitRunnable = new Runnable() {
            @Override
            public void run() {
                if (soundsLoaded) {
                    waitRunnable = null;
                    btnStart.setEnabled(true);
                    beginCountdown(seconds);
                } else {
                    handler.postDelayed(this, 300);
                }
            }
        };
        handler.postDelayed(waitRunnable, 300);
    }

    private void beginCountdown(int seconds) {
        etSeconds.setEnabled(false);
        btnStart.setText("暂停");
        progressBar.setMax(100);
        progressBar.setProgress(0);

        currentSecond = seconds;
        state = State.RUNNING;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        // Delay first tick by 1s so the starting number displays for a full second
        handler.postDelayed(tickRunnable, 1000);
    }

    private void onResetClicked() {
        handler.removeCallbacks(tickRunnable);
        if (waitRunnable != null) {
            handler.removeCallbacks(waitRunnable);
            waitRunnable = null;
        }
        state = State.IDLE;
        currentSecond = 0;
        totalSeconds = 0;
        tvCountdown.setText("--");
        progressBar.setProgress(0);
        btnStart.setText("开始");
        btnStart.setEnabled(true);
        etSeconds.setEnabled(true);
        etSeconds.setText("");
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(tickRunnable);
        if (waitRunnable != null) {
            handler.removeCallbacks(waitRunnable);
        }
        if (soundPool != null) {
            soundPool.release();
        }
    }
}
