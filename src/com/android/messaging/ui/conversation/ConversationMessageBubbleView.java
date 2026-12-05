/*
 * Copyright (C) 2015 The Android Open Source Project
 * Copyright (C) 2024-2025 The LineageOS Project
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
import android.widget.LinearLayout;

/**
 * Container for message text, metadata and attachments.
 *
 * Always measure the actual bound content. The send transition is rendered by
 * PopupTransitionAnimation without changing layout widths, so recycled rows
 * never inherit an animated width or request another layout from onMeasure.
 */
public class ConversationMessageBubbleView extends LinearLayout {
    public ConversationMessageBubbleView(final Context context, final AttributeSet attrs) {
        super(context, attrs);
    }
}
