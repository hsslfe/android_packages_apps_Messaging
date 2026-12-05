/*
 * SPDX-FileCopyrightText: 2025 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.messaging.util;

import android.text.Spannable;
import android.text.SpannableString;
import android.text.TextPaint;
import android.text.style.CharacterStyle;
import android.text.style.UpdateAppearance;
import android.text.style.URLSpan;
import android.text.util.Linkify;
import android.util.Log;
import android.widget.TextView;

import androidx.core.util.Pair;

import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/*
 * Helper class to support Linkify-ing the geo uri scheme, see
 * https://en.wikipedia.org/wiki/Geo_URI_scheme
 */
public class LinkifyHelper {
    public final static String TAG = "LinkifyHelper";
    public final static boolean VERBOSE = false;

    private final static Pattern GEO_URL_PATTERN =
            Pattern.compile("geo:([\\-0-9.]+),([\\-0-9.]+)(?:,([\\-0-9.]+))?(?:\\?(.*))?",
                    Pattern.CASE_INSENSITIVE);


    // Only recognize standalone codes next to explicit verification terminology.
    // Do not color arbitrary numbers, amounts or dates in ordinary messages.
    private static final String VERIFICATION_LABEL =
            "(?:otp|one[- ]time\\s+(?:password|passcode|code)|"
                    + "(?:verification|security|authentication)\\s+code)";
    private static final Pattern CODE_AFTER_LABEL = Pattern.compile(
            "\\b" + VERIFICATION_LABEL
                    + "\\b(?:\\s+for\\s+[^\\r\\n:;,.!?]{1,40}?)?"
                    + "\\s*(?:is\\s*|[:=\\-]\\s*)?(\\p{Nd}{4,8})(?![\\p{L}\\p{N}])",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern CODE_BEFORE_LABEL = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(\\p{Nd}{4,8})\\s+(?:is\\s+)?"
                    + "(?:(?:your|the)\\s+)?" + VERIFICATION_LABEL + "\\b",
            Pattern.CASE_INSENSITIVE);

    /**
     * Highlight explicitly identified verification codes without adding links
     * or changing copy, selection, or existing URL/phone interactions.
     * The span reads the TextView's current link color so it follows bubble
     * direction, theme and selection changes without rebinding the message.
     */
    public static void highlightVerificationCodes(TextView text) {
        final CharSequence content = text.getText();
        final Matcher after = CODE_AFTER_LABEL.matcher(content);
        final Matcher before = CODE_BEFORE_LABEL.matcher(content);
        if (!after.find() && !before.find()) {
            return;
        }
        final SpannableString styled = new SpannableString(content);
        addVerificationSpans(styled, after.reset());
        addVerificationSpans(styled, before.reset());
        text.setText(styled);
    }

    private static void addVerificationSpans(SpannableString text, Matcher matcher) {
        while (matcher.find()) {
            final int start = matcher.start(1);
            final int end = matcher.end(1);
            // Keep the behavior and appearance of existing clickable links.
            if (text.getSpans(start, end, URLSpan.class).length != 0
                    || text.getSpans(start, end, VerificationCodeSpan.class).length != 0) {
                continue;
            }
            text.setSpan(new VerificationCodeSpan(), start, end,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private static final class VerificationCodeSpan extends CharacterStyle
            implements UpdateAppearance {
        @Override
        public void updateDrawState(TextPaint paint) {
            paint.setColor(paint.linkColor);
        }
    }


    // This could have been simpler, but Linkify.addLinks() removes existing links
    // and PHONE_NUMBERS also matches parts of the geo-url
    public static boolean addLinks(TextView text) {
        boolean ret;

        // We need to add and know the geo spans first since Linkify will replace them with
        // phone numbers - therefore we remove those later and replace them with the geo ones
        // again
        Linkify.addLinks(text, GEO_URL_PATTERN, null);
        SpannableString geoSpannable = SpannableString.valueOf(text.getText());
        final URLSpan[] geoSpans = geoSpannable.getSpans(0, geoSpannable.length(), URLSpan.class);

        ArrayList<Pair<Integer, Integer>> geoSpanPairs = new ArrayList<>();
        for (URLSpan geoSpan : geoSpans) {
            geoSpanPairs.add(new Pair<>(geoSpannable.getSpanStart(geoSpan),
                    geoSpannable.getSpanEnd(geoSpan)));
        }

        // We want "ALL" but that's deprecated due to Linkify.MAP_ADDRESSES
        int mask = Linkify.WEB_URLS | Linkify.EMAIL_ADDRESSES | Linkify.PHONE_NUMBERS;

        // This will remove our existing spans
        ret = Linkify.addLinks(text, mask);
        SpannableString s = SpannableString.valueOf(text.getText());

        if (geoSpans.length > 0) {
            ret = true;
            final URLSpan[] allSpans = s.getSpans(0, s.length(), URLSpan.class);
            for (int i = allSpans.length - 1; i >= 0; i--) {
                int spanStart = s.getSpanStart(allSpans[i]);
                int spanEnd = s.getSpanEnd(allSpans[i]);
                for (Pair<Integer, Integer> pair : geoSpanPairs) {
                    if (spanStart >= pair.first && spanStart <= pair.second) {
                        // We have found a span within a geo span
                        if (VERBOSE) {
                            Log.d(TAG, "Removing span between " + spanStart + " and " + spanEnd +
                                    " since it's in range of a geo span (" + pair.first + ", " +
                                    pair.second + ")");
                        }
                        s.removeSpan(allSpans[i]);
                    }
                }
            }
            text.setText(s);
            // Add the geo spans again
            Linkify.addLinks(text, GEO_URL_PATTERN, null);
        }

        return ret;
    }
}
