/*
 * Copyright (C) 2015 The Android Open Source Project
 * Copyright (C) 2025 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.messaging.ui.conversation;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

import com.android.messaging.R;

public class MessageBubbleBackground extends LinearLayout {
    private final  int mSnapWidthPixels;

    public MessageBubbleBackground(Context context, AttributeSet attrs) {
        super(context, attrs);
        mSnapWidthPixels = context.getResources().getDimensionPixelSize(
                R.dimen.conversation_bubble_width_snap);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        // Honor an exact parent constraint. For wrap-content, round the
        // measured content up once, then measure children at the final width
        // before returning, without changing LayoutParams or scheduling layout.
        final int mode = MeasureSpec.getMode(widthMeasureSpec);
        if (mode == MeasureSpec.EXACTLY || mSnapWidthPixels <= 0) {
            return;
        }

        final int widthPadding = getPaddingStart() + getPaddingEnd();
        final int measuredWidth = getMeasuredWidth();
        final int contentWidth = Math.max(0, measuredWidth - widthPadding);
        final long snappedContentWidth =
                ((long) contentWidth + mSnapWidthPixels - 1) / mSnapWidthPixels
                        * mSnapWidthPixels;
        final int maxWidth = mode == MeasureSpec.AT_MOST
                ? MeasureSpec.getSize(widthMeasureSpec) : View.MEASURED_SIZE_MASK;
        final int finalWidth = (int) Math.min(maxWidth, snappedContentWidth + widthPadding);
        if (finalWidth != measuredWidth) {
            super.onMeasure(MeasureSpec.makeMeasureSpec(finalWidth, MeasureSpec.EXACTLY),
                    heightMeasureSpec);
        }
    }
}
