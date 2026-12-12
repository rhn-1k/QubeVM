/*
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.serial;

import android.graphics.Color;
import android.graphics.Typeface;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.Log;

import com.max2idea.android.qube.main.QubeApplication;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Connects to a QEMU serial chardev Unix domain socket and streams terminal I/O
 * to/from the in-app Serial Console UI.
 */
public class SerialConsoleClient {
    private static final String TAG = "SerialConsoleClient";
    private static final int MAX_BUFFER_CHARS = 64 * 1024;

    private static final int STATE_NORMAL = 0;
    private static final int STATE_ESC = 1;
    private static final int STATE_CSI = 2;
    private static final int STATE_OSC = 3;
    private static final int STATE_OSC_ESC = 4;
    private static final int STATE_CHARSET = 5;

    private static final int[] ANSI_COLORS = {
            0xFF1E1E1E, // 0 black
            0xFFCD3131, // 1 red
            0xFF0DBC79, // 2 green
            0xFFE5E510, // 3 yellow
            0xFF2472C8, // 4 blue
            0xFFBC3FBC, // 5 magenta
            0xFF11A8CD, // 6 cyan
            0xFFE5E5E5  // 7 white
    };

    private static final int[] ANSI_BRIGHT_COLORS = {
            0xFF666666, // 0 bright black
            0xFFF14C4C, // 1 bright red
            0xFF23D18B, // 2 bright green
            0xFFF5F543, // 3 bright yellow
            0xFF3B8EEA, // 4 bright blue
            0xFFD670D6, // 5 bright magenta
            0xFF29B8DB, // 6 bright cyan
            0xFFFFFFFF  // 7 bright white
    };

    public interface Listener {
        void onOutputUpdated(CharSequence text);
        void onStateChanged(boolean connected, String status);
    }

    private final String portId;
    private final Listener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService writeExecutor = Executors.newSingleThreadExecutor();
    private final SpannableStringBuilder buffer = new SpannableStringBuilder();

    // Keep parser state across socket reads so split escape sequences don't leak raw codes
    private int escState = STATE_NORMAL;
    private final StringBuilder escParams = new StringBuilder();
    private int currentFg = 0;
    private int currentBg = 0;
    private boolean currentBold = false;

    private volatile boolean running = false;
    private volatile boolean connected = false;
    private LocalSocket socket;
    private OutputStream outputStream;
    private Thread readerThread;

    public SerialConsoleClient(String portId, Listener listener) {
        this.portId = portId;
        this.listener = listener;
    }

    public String getPortId() {
        return portId;
    }

    public boolean isConnected() {
        return connected;
    }

    public synchronized CharSequence getBufferedText() {
        return new SpannableStringBuilder(buffer);
    }

    public synchronized void clearBuffer() {
        buffer.clear();
        notifyOutput("");
    }

    public void start() {
        if (running) return;
        running = true;
        readerThread = new Thread(new Runnable() {
            @Override
            public void run() {
                runLoop();
            }
        }, "SerialConsole-" + portId);
        readerThread.start();
    }

    public void stop() {
        running = false;
        connected = false;
        closeSocket();
        if (readerThread != null) {
            readerThread.interrupt();
        }
        writeExecutor.shutdownNow();
    }

    public void sendText(String text) {
        if (text == null) return;
        sendBytes(text.getBytes(StandardCharsets.UTF_8));
    }

    public void sendBytes(final byte[] data) {
        if (data == null || data.length == 0) return;
        writeExecutor.execute(new Runnable() {
            @Override
            public void run() {
                OutputStream out = outputStream;
                if (out != null && connected) {
                    try {
                        out.write(data);
                        out.flush();
                    } catch (IOException e) {
                        Log.w(TAG, "Write failed: " + e.getMessage());
                    }
                }
            }
        });
    }

    private void runLoop() {
        String socketPath = QubeApplication.getLocalSerialSocketPath(portId);
        byte[] readBuf = new byte[4096];

        // Keep reconnecting to the QEMU Unix socket until the VM stops
        while (running) {
            try {
                notifyState(false, "Connecting...");
                LocalSocket localSocket = new LocalSocket();
                LocalSocketAddress address = new LocalSocketAddress(
                        socketPath, LocalSocketAddress.Namespace.FILESYSTEM);
                localSocket.connect(address);
                socket = localSocket;
                outputStream = localSocket.getOutputStream();
                InputStream in = localSocket.getInputStream();
                connected = true;
                notifyState(true, "Connected");

                int len;
                while (running && (len = in.read(readBuf)) != -1) {
                    if (len > 0) {
                        String chunk = new String(readBuf, 0, len, StandardCharsets.UTF_8);
                        appendOutput(chunk);
                    }
                }
            } catch (IOException e) {
                if (running) {
                    Log.d(TAG, "Serial socket waiting/reconnecting (" + portId + "): " + e.getMessage());
                }
            } finally {
                connected = false;
                closeSocket();
            }

            if (running) {
                notifyState(false, "Waiting for VM...");
                try {
                    Thread.sleep(750);
                } catch (InterruptedException ignored) {
                    break;
                }
            }
        }
    }

    private void closeSocket() {
        try {
            if (outputStream != null) {
                outputStream.close();
            }
        } catch (IOException ignored) {
        }
        outputStream = null;
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
        socket = null;
    }

    // Parse ANSI/VT escape sequences and apply SGR colors instead of printing raw escape garbage
    private synchronized void appendOutput(String chunk) {
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < chunk.length(); i++) {
            char c = chunk.charAt(i);
            switch (escState) {
                case STATE_NORMAL:
                    if (c == 0x1B) {
                        flushRun(run);
                        escState = STATE_ESC;
                    } else if (c == 0x9B) {
                        flushRun(run);
                        escParams.setLength(0);
                        escState = STATE_CSI;
                    } else if (c == '\r') {
                        // Ignore CR, LF handles line breaks
                    } else if (c == '\b' || c == 0x7F) {
                        flushRun(run);
                        if (buffer.length() > 0 && buffer.charAt(buffer.length() - 1) != '\n') {
                            buffer.delete(buffer.length() - 1, buffer.length());
                        }
                    } else if (c == '\n' || c == '\t' || c >= 0x20) {
                        run.append(c);
                    }
                    break;

                case STATE_ESC:
                    if (c == '[') {
                        escParams.setLength(0);
                        escState = STATE_CSI;
                    } else if (c == ']') {
                        escState = STATE_OSC;
                    } else if (c == '(' || c == ')' || c == '*' || c == '+') {
                        escState = STATE_CHARSET;
                    } else {
                        escState = STATE_NORMAL;
                    }
                    break;

                case STATE_CSI:
                    if (c >= 0x40 && c <= 0x7E) {
                        if (c == 'm') {
                            applySgr(escParams.toString());
                        }
                        escState = STATE_NORMAL;
                    } else if (escParams.length() < 64) {
                        escParams.append(c);
                    }
                    break;

                case STATE_OSC:
                    if (c == 0x07) {
                        escState = STATE_NORMAL;
                    } else if (c == 0x1B) {
                        escState = STATE_OSC_ESC;
                    }
                    break;

                case STATE_OSC_ESC:
                    escState = (c == '\\') ? STATE_NORMAL : STATE_OSC;
                    break;

                case STATE_CHARSET:
                    escState = STATE_NORMAL;
                    break;
            }
        }
        flushRun(run);

        if (buffer.length() > MAX_BUFFER_CHARS) {
            buffer.delete(0, buffer.length() - MAX_BUFFER_CHARS);
        }
        notifyOutput(new SpannableStringBuilder(buffer));
    }

    // Append text run with active ANSI foreground/background/bold spans
    private void flushRun(StringBuilder run) {
        if (run.length() == 0) return;
        int start = buffer.length();
        buffer.append(run);
        int end = buffer.length();
        if (currentFg != 0) {
            buffer.setSpan(new ForegroundColorSpan(currentFg), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (currentBg != 0) {
            buffer.setSpan(new BackgroundColorSpan(currentBg), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (currentBold) {
            buffer.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        run.setLength(0);
    }

    // Map ANSI SGR codes (colors, bright, 256-color, RGB, bold, reset) to active text style
    private void applySgr(String paramsStr) {
        if (paramsStr.isEmpty()) {
            currentFg = 0;
            currentBg = 0;
            currentBold = false;
            return;
        }
        String[] parts = paramsStr.split(";");
        for (int i = 0; i < parts.length; i++) {
            int code = parseIntSafe(parts[i], 0);
            if (code == 0) {
                currentFg = 0;
                currentBg = 0;
                currentBold = false;
            } else if (code == 1) {
                currentBold = true;
            } else if (code == 22) {
                currentBold = false;
            } else if (code >= 30 && code <= 37) {
                currentFg = currentBold ? ANSI_BRIGHT_COLORS[code - 30] : ANSI_COLORS[code - 30];
            } else if (code == 39) {
                currentFg = 0;
            } else if (code >= 40 && code <= 47) {
                currentBg = ANSI_COLORS[code - 40];
            } else if (code == 49) {
                currentBg = 0;
            } else if (code >= 90 && code <= 97) {
                currentFg = ANSI_BRIGHT_COLORS[code - 90];
            } else if (code >= 100 && code <= 107) {
                currentBg = ANSI_BRIGHT_COLORS[code - 100];
            } else if ((code == 38 || code == 48) && i + 1 < parts.length) {
                int mode = parseIntSafe(parts[i + 1], -1);
                if (mode == 5 && i + 2 < parts.length) {
                    int color = xterm256Color(parseIntSafe(parts[i + 2], 0));
                    if (code == 38) currentFg = color;
                    else currentBg = color;
                    i += 2;
                } else if (mode == 2 && i + 4 < parts.length) {
                    int r = clampByte(parseIntSafe(parts[i + 2], 0));
                    int g = clampByte(parseIntSafe(parts[i + 3], 0));
                    int b = clampByte(parseIntSafe(parts[i + 4], 0));
                    int color = Color.rgb(r, g, b);
                    if (code == 38) currentFg = color;
                    else currentBg = color;
                    i += 4;
                }
            }
        }
    }

    private int xterm256Color(int idx) {
        if (idx < 0) idx = 0;
        if (idx < 8) return ANSI_COLORS[idx];
        if (idx < 16) return ANSI_BRIGHT_COLORS[idx - 8];
        if (idx < 232) {
            int n = idx - 16;
            int r = (n / 36) * 51;
            int g = ((n / 6) % 6) * 51;
            int b = (n % 6) * 51;
            return Color.rgb(r, g, b);
        }
        int gray = 8 + (idx - 232) * 10;
        return Color.rgb(gray, gray, gray);
    }

    private int clampByte(int v) {
        if (v < 0) return 0;
        if (v > 255) return 255;
        return v;
    }

    private int parseIntSafe(String s, int fallback) {
        if (s == null || s.isEmpty()) return fallback;
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void notifyOutput(final CharSequence text) {
        if (listener == null) return;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                listener.onOutputUpdated(text);
            }
        });
    }

    private void notifyState(final boolean isConnected, final String status) {
        if (listener == null) return;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                listener.onStateChanged(isConnected, status);
            }
        });
    }
}
