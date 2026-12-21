/*
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.screen;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.text.InputType;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.max2idea.android.qube.keyboard.KeyboardUtils;
import com.max2idea.android.qube.toast.ToastUtils;
import com.max2idea.android.qube.ui.TextInputs;
import com.qube.emu.lib.R;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Shows and edits the list of VGA resolutions stored in the BIOS
public class ScreenResolutionDialog {
    private static final String TAG = "ScreenResolutionDialog";

    private final Activity activity;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<ScreenResolutionConfig.VideoMode> modes = new ArrayList<>();
    private AlertDialog dialog;
    private RecyclerView list;
    private TextView empty;
    private ResolutionAdapter adapter;
    private boolean readError;

    public ScreenResolutionDialog(Activity activity) {
        this.activity = activity;
    }

    public void show() {
        View view = activity.getLayoutInflater().inflate(R.layout.dialog_screen_resolution, null);
        ImageButton addButton = view.findViewById(R.id.btnAddResolution);
        ImageButton resetButton = view.findViewById(R.id.btnResetResolutions);
        list = view.findViewById(R.id.resolutionList);
        empty = view.findViewById(R.id.resolutionEmpty);

        adapter = new ResolutionAdapter();
        list.setLayoutManager(new LinearLayoutManager(activity));
        list.setAdapter(adapter);

        dialog = new MaterialAlertDialogBuilder(activity)
                .setView(view)
                .setNegativeButton(R.string.Cancel, null)
                .create();

        addButton.setOnClickListener(v -> promptAddResolution());
        resetButton.setOnClickListener(v -> applyModes(null, true));

        dialog.show();
        loadModes();
    }

    private boolean isDialogAlive() {
        return dialog.isShowing() && !activity.isFinishing();
    }

    private void loadModes() {
        executor.execute(() -> {
            final List<ScreenResolutionConfig.VideoMode> loaded =
                    ScreenResolutionConfig.readVideoModes(activity);
            activity.runOnUiThread(() -> {
                if (!isDialogAlive())
                    return;
                modes.clear();
                readError = loaded == null;
                if (loaded != null)
                    modes.addAll(loaded);
                adapter.notifyDataSetChanged();
                updateEmpty();
            });
        });
    }

    private void updateEmpty() {
        if (modes.isEmpty()) {
            if (readError)
                empty.setText(R.string.error_reading_resolutions);
            else
                empty.setText(R.string.no_resolutions);
            empty.setVisibility(View.VISIBLE);
        } else {
            empty.setVisibility(View.GONE);
        }
    }

    private void applyModes(final List<ScreenResolutionConfig.VideoMode> updated, final boolean reset) {
        executor.execute(() -> {
            final boolean ok;
            if (reset)
                ok = ScreenResolutionConfig.resetVideoModes(activity);
            else
                ok = ScreenResolutionConfig.applyVideoModes(activity, updated);
            final List<ScreenResolutionConfig.VideoMode> result;
            if (ok)
                result = ScreenResolutionConfig.readVideoModes(activity);
            else
                result = null;
            activity.runOnUiThread(() -> {
                if (!isDialogAlive())
                    return;
                if (!ok) {
                    if (reset)
                        Log.e(TAG, "Could not restore default resolutions");
                    else
                        Log.e(TAG, "Could not update screen resolutions");
                    ToastUtils.toastShort(activity, activity.getString(R.string.error_updating_resolutions));
                    return;
                }
                modes.clear();
                readError = result == null;
                if (result != null)
                    modes.addAll(result);
                adapter.notifyDataSetChanged();
                updateEmpty();
                if (reset)
                    ToastUtils.toastShort(activity, activity.getString(R.string.resolutions_restored));
                else
                    ToastUtils.toastShort(activity, activity.getString(R.string.resolutions_updated));
            });
        });
    }

    // Long press asks before deleting a resolution
    private void confirmDelete(final int position) {
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.resolution_dialog_title)
                .setMessage(R.string.confirm_delete_resolution)
                .setIcon(R.drawable.delete_24px)
                .setCancelable(false)
                .setPositiveButton(android.R.string.yes, (d, w) -> {
                    List<ScreenResolutionConfig.VideoMode> updated = new ArrayList<>(modes);
                    updated.remove(position);
                    applyModes(updated, false);
                })
                .setNegativeButton(android.R.string.no, null)
                .show();
    }

    private void promptAddResolution() {
        LinearLayout root = TextInputs.newContainer(activity);

        TextInputLayout widthLayout = TextInputs.add(root);
        widthLayout.setHint(R.string.resolution_width);
        final EditText widthInput = widthLayout.getEditText();
        widthInput.setInputType(InputType.TYPE_CLASS_NUMBER);

        TextInputLayout heightLayout = TextInputs.add(root);
        heightLayout.setHint(R.string.resolution_height);
        final EditText heightInput = heightLayout.getEditText();
        heightInput.setInputType(InputType.TYPE_CLASS_NUMBER);

        TextView depthTitle = new TextView(activity);
        depthTitle.setText(R.string.resolution_depth);
        depthTitle.setPadding(0, 12, 0, 0);
        root.addView(depthTitle);

        final String[] depths = {"32", "24", "16", "8"};
        final Spinner depthSpinner = new Spinner(activity);
        ArrayAdapter<String> depthAdapter = new ArrayAdapter<>(activity, R.layout.custom_spinner_item, depths);
        depthAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        depthSpinner.setAdapter(depthAdapter);
        root.addView(depthSpinner);

        final AlertDialog addDialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.add_resolution)
                .setIcon(R.drawable.ic_plus)
                .setCancelable(false)
                .setView(root)
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        KeyboardUtils.clearImeFocus(addDialog.getWindow().getDecorView(), root);
        addDialog.show();
        addDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int width;
            int height;
            try {
                width = Integer.parseInt(widthInput.getText().toString().trim());
                height = Integer.parseInt(heightInput.getText().toString().trim());
            } catch (NumberFormatException ex) {
                ToastUtils.toastShort(activity, activity.getString(R.string.invalid_resolution));
                return;
            }
            if (width <= 0 || height <= 0) {
                ToastUtils.toastShort(activity, activity.getString(R.string.invalid_resolution));
                return;
            }
            int depth = Integer.parseInt(depths[depthSpinner.getSelectedItemPosition()]);
            List<ScreenResolutionConfig.VideoMode> updated = new ArrayList<>(modes);
            updated.add(new ScreenResolutionConfig.VideoMode(0, width, height, depth));
            addDialog.dismiss();
            applyModes(updated, false);
        });
    }

    @SuppressLint("NotifyDataSetChanged")
    private class ResolutionAdapter extends RecyclerView.Adapter<ResolutionAdapter.Holder> {

        @Override
        public Holder onCreateViewHolder(ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_screen_resolution, parent, false));
        }

        @Override
        public void onBindViewHolder(final Holder holder, final int position) {
            final ScreenResolutionConfig.VideoMode mode = modes.get(position);
            holder.button.setText(activity.getString(
                    R.string.resolution_item_format, mode.width, mode.height, mode.depth));
            holder.button.setOnLongClickListener(v -> {
                confirmDelete(position);
                return true;
            });
        }

        @Override
        public int getItemCount() {
            return modes.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            final MaterialButton button;

            Holder(View itemView) {
                super(itemView);
                button = (MaterialButton) itemView;
            }
        }
    }
}
