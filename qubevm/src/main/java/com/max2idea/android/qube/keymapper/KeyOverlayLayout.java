package com.max2idea.android.qube.keymapper;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;

// keeps its children at full height so keycaps do not move while the toolbar animates
public class KeyOverlayLayout extends FrameLayout {
    public KeyOverlayLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        // the parent top equals the space taken by the toolbar
        int offset = ((View) getParent()).getTop();
        int width = right - left;
        int height = bottom - top;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            child.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height + offset, MeasureSpec.EXACTLY));
            child.layout(0, -offset, width, height);
        }
    }
}
