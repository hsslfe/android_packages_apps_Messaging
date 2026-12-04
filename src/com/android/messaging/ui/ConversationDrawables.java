/*
 * Copyright (C) 2015 The Android Open Source Project
 * Copyright (C) 2024 The LineageOS Project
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
package com.android.messaging.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.Drawable;

import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.ColorUtils;

import com.android.messaging.Factory;
import com.android.messaging.R;
import com.android.messaging.util.ImageUtils;

/**
 * A singleton cache that holds tinted drawable resources for displaying messages, such as
 * message bubbles, audio attachments etc.
 */
public class ConversationDrawables {
    private static ConversationDrawables sInstance;

    // Cache the color filtered bubble drawables so that we don't need to create a
    // new one for each ConversationMessageView.
    private Drawable mIncomingBubbleNoArrowDrawable;
    private Drawable mOutgoingBubbleNoArrowDrawable;
    private Drawable mAudioPlayButtonDrawable;
    private Drawable mAudioPauseButtonDrawable;
    private Drawable mIncomingAudioProgressBackgroundDrawable;
    private Drawable mOutgoingAudioProgressBackgroundDrawable;
    private Drawable mAudioProgressForegroundDrawable;
    private Drawable mFastScrollThumbDrawable;
    private Drawable mFastScrollThumbPressedDrawable;
    private Drawable mFastScrollPreviewDrawableLeft;
    private Drawable mFastScrollPreviewDrawableRight;
    private final Context mContext;
    private int mOutgoingBubbleColor;
    private int mIncomingBubbleColor;
    private int mIncomingErrorBubbleColor;
    private int mIncomingAudioButtonColor;
    private int mSelectedBubbleColor;
    private int mThemeColor;

    public static ConversationDrawables get() {
        if (sInstance == null) {
            sInstance = new ConversationDrawables(Factory.get().getApplicationContext());
        }
        return sInstance;
    }

    private ConversationDrawables(final Context context) {
        mContext = context;
        // Pre-create all the drawables.
        updateDrawables();
    }

    public int getConversationThemeColor() {
        return mThemeColor;
    }

    public void updateDrawables() {
        final Resources resources = mContext.getResources();
        final Resources.Theme theme = mContext.getTheme();

        mIncomingBubbleNoArrowDrawable = ResourcesCompat.getDrawable(resources,
                R.drawable.message_bubble_incoming_no_arrow, theme);
        mOutgoingBubbleNoArrowDrawable = ResourcesCompat.getDrawable(resources,
                R.drawable.message_bubble_outgoing_no_arrow, theme);
        mAudioPlayButtonDrawable = ResourcesCompat.getDrawable(resources,
                R.drawable.ic_play_light, theme);
        mAudioPauseButtonDrawable = ResourcesCompat.getDrawable(resources,
                R.drawable.ic_pause_light, theme);
        mIncomingAudioProgressBackgroundDrawable = ResourcesCompat.getDrawable(resources,
                R.drawable.audio_progress_bar_background_incoming, theme);
        mOutgoingAudioProgressBackgroundDrawable = ResourcesCompat.getDrawable(resources,
                R.drawable.audio_progress_bar_background_outgoing, theme);
        mAudioProgressForegroundDrawable = ResourcesCompat.getDrawable(resources,
                R.drawable.audio_progress_bar_progress, theme);
        mFastScrollThumbDrawable = ResourcesCompat.getDrawable(resources,
                R.drawable.fastscroll_thumb, theme);
        mFastScrollThumbPressedDrawable = ResourcesCompat.getDrawable(resources,
                R.drawable.fastscroll_thumb_pressed, theme);
        mFastScrollPreviewDrawableLeft = ResourcesCompat.getDrawable(resources,
                R.drawable.fastscroll_preview_left, theme);
        mFastScrollPreviewDrawableRight = ResourcesCompat.getDrawable(resources,
                R.drawable.fastscroll_preview_right, theme);
        // Theme-qualified tonal resources keep the wallpaper-derived hue intact.
        mOutgoingBubbleColor = resources.getColor(R.color.message_bubble_color_outgoing, theme);
        mIncomingBubbleColor = resources.getColor(R.color.expressive_incoming_bubble, theme);
        if ((resources.getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES) {
            // Simulate a 20% translucent accent against a coordinated Monet backing,
            // then dim it by 10%. Precompose into an opaque color, not a transparent
            // drawable or a blur layer, to keep scrolling and text contrast stable.
            mOutgoingBubbleColor = ColorUtils.blendARGB(
                    ColorUtils.blendARGB(mOutgoingBubbleColor, mIncomingBubbleColor, .20f),
                    Color.BLACK, .10f);
        }
        mIncomingErrorBubbleColor =
                resources.getColor(R.color.message_error_bubble_color_incoming, theme);
        mIncomingAudioButtonColor =
                resources.getColor(R.color.message_audio_button_color_incoming, theme);
        mSelectedBubbleColor = resources.getColor(R.color.message_bubble_color_selected, theme);
        mThemeColor = resources.getColor(R.color.primary_color, theme);
    }

    public Drawable getBubbleDrawable(final boolean selected, final boolean incoming,
                                      final boolean isError, final String identifier) {
        final Drawable protoDrawable;
        if (incoming) {
            protoDrawable = mIncomingBubbleNoArrowDrawable;
        } else {
            protoDrawable = mOutgoingBubbleNoArrowDrawable;
        }

        int color;
        if (selected) {
            color = mSelectedBubbleColor;
        } else if (incoming) {
            if (isError) {
                color = mIncomingErrorBubbleColor;
            } else {
                // All received bubbles share the current Monet surface.
                // Per-contact avatar colors must not override message contrast.
                color = mIncomingBubbleColor;
            }
        } else {
            color = mOutgoingBubbleColor;
        }

        return ImageUtils.getTintedDrawable(mContext, protoDrawable, color);
    }

    private int getAudioButtonColor(final boolean incoming) {
        return incoming ? mIncomingAudioButtonColor
                : mContext.getResources().getColor(R.color.message_text_color_outgoing,
                        mContext.getTheme());
    }

    public Drawable getPlayButtonDrawable(final boolean incoming) {
        return ImageUtils.getTintedDrawable(
                mContext, mAudioPlayButtonDrawable, getAudioButtonColor(incoming));
    }

    public Drawable getPauseButtonDrawable(final boolean incoming) {
        return ImageUtils.getTintedDrawable(
                mContext, mAudioPauseButtonDrawable, getAudioButtonColor(incoming));
    }

    public Drawable getAudioProgressDrawable(final boolean incoming) {
        return ImageUtils.getTintedDrawable(
                mContext, mAudioProgressForegroundDrawable, getAudioButtonColor(incoming));
    }

    public Drawable getAudioProgressBackgroundDrawable(final boolean incoming) {
        return incoming ? mIncomingAudioProgressBackgroundDrawable :
            mOutgoingAudioProgressBackgroundDrawable;
    }

    public Drawable getFastScrollThumbDrawable(final boolean pressed) {
        if (pressed) {
            return ImageUtils.getTintedDrawable(mContext, mFastScrollThumbPressedDrawable,
                    mThemeColor);
        } else {
            return mFastScrollThumbDrawable;
        }
    }

    public Drawable getFastScrollPreviewDrawable(boolean positionRight) {
        Drawable protoDrawable = positionRight ? mFastScrollPreviewDrawableRight :
            mFastScrollPreviewDrawableLeft;
        return ImageUtils.getTintedDrawable(mContext, protoDrawable, mThemeColor);
    }
}
