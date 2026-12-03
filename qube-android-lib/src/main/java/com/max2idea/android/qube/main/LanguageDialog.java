/*
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.main;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.button.MaterialButton;
import com.qube.emu.lib.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// Single choice list of the app languages
public class LanguageDialog {

    public interface OnLanguageSelectedListener {
        void onLanguageSelected(String language);
    }

    private final Activity activity;
    private final String selected;
    private final OnLanguageSelectedListener listener;

    public LanguageDialog(Activity activity, String selected, OnLanguageSelectedListener listener) {
        this.activity = activity;
        this.selected = selected;
        this.listener = listener;
    }

    // English plus every language that has its own app_language string
    public static ArrayList<String> getLanguageValues(Context context) {
        ArrayList<String> arrList = new ArrayList<>();
        arrList.add("en");
        String english = getLanguageString(context, "en");
        for (String tag : context.getAssets().getLocales()) {
            String language = Locale.forLanguageTag(tag).getLanguage();
            if (!language.isEmpty() && !arrList.contains(language) && !getLanguageString(context, language).equals(english))
                arrList.add(language);
        }
        return arrList;
    }

    public static String getCurrentLanguage(Context context) {
        String language = context.getResources().getConfiguration().getLocales().get(0).getLanguage();
        return getLanguageValues(context).contains(language) ? language : "en";
    }

    // The language name written in that language
    public static String getDisplayName(String language) {
        Locale locale = Locale.forLanguageTag(language);
        String name = locale.getDisplayLanguage(locale);
        return name.substring(0, 1).toUpperCase(locale) + name.substring(1);
    }

    private static String getLanguageString(Context context, String language) {
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(Locale.forLanguageTag(language));
        return context.createConfigurationContext(config).getString(R.string.app_language);
    }

    public void show() {
        View view = activity.getLayoutInflater().inflate(R.layout.dialog_language, null);
        RecyclerView list = view.findViewById(R.id.languageList);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.app_language)
                .setIcon(R.drawable.language_24px)
                .setView(view)
                .setNegativeButton(R.string.Cancel, null)
                .create();
        // ignore taps during the close delay, so the language is only applied once
        boolean[] done = {false};
        LanguageAdapter adapter = new LanguageAdapter(getLanguageValues(activity), selected, language -> {
            if (done[0])
                return;
            done[0] = true;
            // let the ripple animation play before closing
            list.postDelayed(() -> {
                dialog.dismiss();
                if (!language.equals(selected))
                    listener.onLanguageSelected(language);
            }, 200);
        });
        LinearLayoutManager layoutManager = new LinearLayoutManager(activity);
        list.setLayoutManager(layoutManager);
        list.setAdapter(adapter);
        layoutManager.scrollToPositionWithOffset(adapter.positionOf(selected), 0);

        dialog.show();
    }

    private static class LanguageAdapter extends RecyclerView.Adapter<LanguageAdapter.Holder> {
        private final List<String> languages;
        private final String selected;
        private final OnLanguageSelectedListener listener;

        LanguageAdapter(List<String> languages, String selected, OnLanguageSelectedListener listener) {
            this.languages = languages;
            this.selected = selected;
            this.listener = listener;
        }

        int positionOf(String language) {
            return Math.max(languages.indexOf(language), 0);
        }

        @Override
        public Holder onCreateViewHolder(ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_keyboard_layout, parent, false));
        }

        @Override
        public void onBindViewHolder(Holder holder, int position) {
            String language = languages.get(position);
            holder.button.setText(getDisplayName(language));
            holder.button.setChecked(language.equals(selected));
            holder.button.setOnClickListener(v -> listener.onLanguageSelected(language));
        }

        @Override
        public int getItemCount() {
            return languages.size();
        }

        static class Holder extends RecyclerView.ViewHolder {
            final MaterialButton button;

            Holder(View itemView) {
                super(itemView);
                button = (MaterialButton) itemView;
            }
        }
    }
}
