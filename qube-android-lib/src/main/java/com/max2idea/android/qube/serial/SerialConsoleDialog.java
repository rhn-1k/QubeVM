/*
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.serial;

import android.app.Activity;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.qube.emu.lib.R;
import com.max2idea.android.qube.keyboard.KeyboardUtils;
import com.max2idea.android.qube.machine.Machine;
import com.max2idea.android.qube.toast.ToastUtils;

import java.util.ArrayList;

/**
 * Shared interactive serial console dialog used by both QubeActivity (nographic)
 * and QubeQGEActivity.
 */
public class SerialConsoleDialog {

    private AlertDialog dialog;
    private Spinner portSpinner;
    private TextView statusText;
    private ScrollView consoleScroll;
    private TextView consoleOutput;
    private TextInputEditText consoleInput;
    private final ArrayList<SerialPortConfig> consolePorts = new ArrayList<>();
    private final ArrayList<SerialConsoleClient> clients = new ArrayList<>();
    private int activeIndex = 0;
    private String defaultLabel = "Serial";

    // Start background serial clients for all Terminal-backend ports so output buffers even when dialog is closed
    public void startClients(Machine machine) {
        stopClientsOnly();
        consolePorts.clear();
        if (machine == null) {
            return;
        }
        defaultLabel = machine.getDefaultSerialLabel();
        for (SerialPortConfig port : machine.getSerialPorts()) {
            if (port.isEnabled() && SerialPortConfig.BACKEND_TERMINAL.equals(port.getBackend())) {
                consolePorts.add(port);
                final int portIdx = clients.size();
                SerialConsoleClient client = new SerialConsoleClient(port.getId(), new SerialConsoleClient.Listener() {
                    @Override
                    public void onOutputUpdated(CharSequence text) {
                        if (portIdx == activeIndex && consoleOutput != null
                                && dialog != null && dialog.isShowing()) {
                            consoleOutput.setText(text);
                            if (consoleScroll != null) {
                                consoleScroll.post(new Runnable() {
                                    @Override
                                    public void run() {
                                        if (consoleScroll != null) {
                                            consoleScroll.fullScroll(View.FOCUS_DOWN);
                                        }
                                    }
                                });
                            }
                        }
                    }

                    @Override
                    public void onStateChanged(boolean connected, String status) {
                        if (portIdx == activeIndex && statusText != null
                                && dialog != null && dialog.isShowing()) {
                            statusText.setText(status);
                        }
                    }
                });
                clients.add(client);
                client.start();
            }
        }
    }

    public boolean hasPorts() {
        return !consolePorts.isEmpty();
    }

    public void toggle(Activity activity) {
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        } else {
            show(activity);
        }
    }

    // Show interactive terminal dialog with port switcher, quick control keys, and pill command input
    public void show(final Activity activity) {
        if (consolePorts.isEmpty()) {
            ToastUtils.toastLong(activity, activity.getString(R.string.no_serial_console_ports));
            return;
        }
        if (dialog != null && dialog.isShowing()) {
            refreshActiveConsole();
            return;
        }

        View dialogView = activity.getLayoutInflater().inflate(R.layout.dialog_serial_console, null);
        portSpinner = dialogView.findViewById(R.id.serialPortSpinner);
        statusText = dialogView.findViewById(R.id.serialStatusText);
        consoleScroll = dialogView.findViewById(R.id.serialConsoleScroll);
        consoleOutput = dialogView.findViewById(R.id.serialConsoleOutput);
        TextInputLayout inputLayout = dialogView.findViewById(R.id.serialConsoleInputLayout);
        inputLayout.setHint(R.string.serial_input_hint);
        inputLayout.setStartIconDrawable(R.drawable.terminal_24px);
        consoleInput = (TextInputEditText) inputLayout.getEditText();
        consoleInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        consoleInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
        consoleInput.setTypeface(Typeface.MONOSPACE);

        Button btnCtrlC = dialogView.findViewById(R.id.btnSerialCtrlC);
        Button btnTab = dialogView.findViewById(R.id.btnSerialTab);
        Button btnClear = dialogView.findViewById(R.id.btnSerialClear);
        Button btnSend = dialogView.findViewById(R.id.btnSerialSend);

        if (btnCtrlC != null) {
            btnCtrlC.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sendBytes(new byte[]{0x03});
                }
            });
        }
        if (btnTab != null) {
            btnTab.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sendBytes(new byte[]{0x09});
                }
            });
        }
        if (btnClear != null) {
            btnClear.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    SerialConsoleClient client = getActiveClient();
                    if (client != null) {
                        client.clearBuffer();
                    }
                    if (consoleOutput != null) {
                        consoleOutput.setText("");
                    }
                }
            });
        }
        if (btnSend != null) {
            btnSend.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    submitInput();
                }
            });
        }
        if (consoleInput != null) {
            consoleInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
                @Override
                public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                    if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE
                            || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                        submitInput();
                        return true;
                    }
                    return false;
                }
            });
        }

        if (portSpinner != null) {
            ArrayList<String> labels = new ArrayList<>();
            for (int i = 0; i < consolePorts.size(); i++) {
                SerialPortConfig pCfg = consolePorts.get(i);
                String lbl = (pCfg.getLabel() != null && !pCfg.getLabel().isEmpty())
                        ? pCfg.getLabel()
                        : (defaultLabel + " " + i);
                labels.add(lbl + " (" + pCfg.getType() + ")");
            }
            ArrayAdapter<String> adapter = new ArrayAdapter<>(activity, R.layout.custom_spinner_item, labels);
            adapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
            portSpinner.setAdapter(adapter);
            if (activeIndex >= 0 && activeIndex < labels.size()) {
                portSpinner.setSelection(activeIndex);
            }
            portSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    activeIndex = position;
                    refreshActiveConsole();
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {
                }
            });
        }

        dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.console_toggle)
                .setView(dialogView)
                .setNegativeButton(R.string.close, null)
                .create();
        // Clear dialog view refs on dismiss while keeping serial clients running in background
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                if (consoleInput != null) {
                    KeyboardUtils.hideKeyboard(activity, consoleInput);
                }
                portSpinner = null;
                statusText = null;
                consoleScroll = null;
                consoleOutput = null;
                consoleInput = null;
            }
        });
        // the input gives up focus once the soft keyboard closes
        boolean[] imeShown = {false};
        ViewCompat.setOnApplyWindowInsetsListener(dialog.getWindow().getDecorView(), (v, insets) -> {
            boolean visible = insets.isVisible(WindowInsetsCompat.Type.ime());
            if (imeShown[0] && !visible)
                dialogView.requestFocus();
            imeShown[0] = visible;
            return ViewCompat.onApplyWindowInsets(v, insets);
        });
        dialog.show();
        refreshActiveConsole();
    }

    public void stop() {
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        }
        dialog = null;
        stopClientsOnly();
    }

    private void stopClientsOnly() {
        for (SerialConsoleClient client : clients) {
            client.stop();
        }
        clients.clear();
    }

    private SerialConsoleClient getActiveClient() {
        if (activeIndex >= 0 && activeIndex < clients.size()) {
            return clients.get(activeIndex);
        }
        return null;
    }

    private void refreshActiveConsole() {
        SerialConsoleClient client = getActiveClient();
        if (client == null) return;
        if (consoleOutput != null) {
            consoleOutput.setText(client.getBufferedText());
            if (consoleScroll != null) {
                consoleScroll.post(new Runnable() {
                    @Override
                    public void run() {
                        if (consoleScroll != null) {
                            consoleScroll.fullScroll(View.FOCUS_DOWN);
                        }
                    }
                });
            }
        }
        if (statusText != null) {
            statusText.setText(client.isConnected() ? "Connected" : "Connecting...");
        }
    }

    private void submitInput() {
        if (consoleInput == null || consoleInput.getText() == null) return;
        String text = consoleInput.getText().toString();
        consoleInput.setText("");
        SerialConsoleClient client = getActiveClient();
        if (client != null) {
            // Serial terminals expect CR rather than LF to submit a command
            client.sendText(text + "\r");
        }
    }

    private void sendBytes(byte[] data) {
        SerialConsoleClient client = getActiveClient();
        if (client != null) {
            client.sendBytes(data);
        }
    }
}
