/*
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.google.android.material.textfield.TextInputLayout;
import com.qube.emu.lib.R;

// Builds dialog content around the shared text input (generic_text_input.xml)
public class TextInputs {

    // Vertical container with the standard dialog padding
    public static LinearLayout newContainer(Context context) {
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFocusable(true);
        root.setFocusableInTouchMode(true);
        root.setPadding(48, 24, 48, 12);
        return root;
    }

    public static TextInputLayout add(ViewGroup parent) {
        TextInputLayout input = (TextInputLayout) LayoutInflater.from(parent.getContext())
                .inflate(R.layout.generic_text_input, parent, false);
        parent.addView(input);
        return input;
    }
}
