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
package com.android.messaging.datamodel.media;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.VectorDrawable;
import android.net.Uri;
import android.text.TextUtils;

import androidx.core.content.res.ResourcesCompat;
import androidx.exifinterface.media.ExifInterface;

import com.android.messaging.R;
import com.android.messaging.util.Assert;
import com.android.messaging.util.AvatarUriUtil;
import com.android.messaging.util.LogUtil;
import com.android.messaging.util.UriUtil;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

public class AvatarRequest extends UriImageRequest<AvatarRequestDescriptor> {
    private static final float SCALING_FACTOR = 1.33f;
    private static final int[] AVATAR_TONES = {
            R.color.expressive_avatar_tone_light,
            R.color.expressive_avatar_tone_medium,
            R.color.expressive_avatar_tone_deep
    };

    public AvatarRequest(final Context context,
            final AvatarRequestDescriptor descriptor) {
        super(context, descriptor);
    }

    @Override
    protected InputStream getInputStreamForResource() throws FileNotFoundException {
        if (UriUtil.isLocalResourceUri(mDescriptor.uri)) {
            return super.getInputStreamForResource();
        } else {
            final Uri primaryUri = AvatarUriUtil.getPrimaryUri(mDescriptor.uri);
            Assert.isTrue(UriUtil.isLocalResourceUri(primaryUri));
            return mContext.getContentResolver().openInputStream(primaryUri);
        }
    }

    /**
     * We can load multiple types of images for avatars depending on the uri. The uri should be
     * built by {@link com.android.messaging.util.AvatarUriUtil} which will decide on
     * what uri to build based on the available profile photo and name. Here we will check if the
     * image is a local resource (ie profile photo uri), if the resource isn't a local one we will
     * generate a tile with the first letter of the name.
     */
    @Override
    protected ImageResource loadMediaInternal(List<MediaRequest<ImageResource>> chainedTasks)
            throws IOException {
        Assert.isNotMainThread();
        String avatarType = AvatarUriUtil.getAvatarType(mDescriptor.uri);
        Bitmap bitmap = null;
        int orientation = ExifInterface.ORIENTATION_NORMAL;
        final boolean isLocalResourceUri = UriUtil.isLocalResourceUri(mDescriptor.uri) ||
                AvatarUriUtil.TYPE_LOCAL_RESOURCE_URI.equals(avatarType);
        if (isLocalResourceUri) {
            try {
                ImageResource imageResource = super.loadMediaInternal(chainedTasks);
                bitmap = imageResource.getBitmap();
                orientation = imageResource.mOrientation;
            } catch (Exception ex) {
                // If we encountered any exceptions trying to load the local avatar resource,
                // fall back to generated avatar.
                LogUtil.w(LogUtil.BUGLE_IMAGE_TAG, "AvatarRequest: failed to load local avatar " +
                        "resource, switching to fallback rendering", ex);
            }
        }

        final int width = mDescriptor.desiredWidth;
        final int height = mDescriptor.desiredHeight;
        // Check to see if we already got the bitmap. If not get a fallback avatar
        if (bitmap == null) {
            Uri generatedUri = mDescriptor.uri;
            if (isLocalResourceUri) {
                // If we are here, we just failed to load the local resource. Use the fallback Uri
                // if possible.
                generatedUri = AvatarUriUtil.getFallbackUri(mDescriptor.uri);
                if (generatedUri == null) {
                    // No fallback Uri was provided, use the default avatar.
                    generatedUri = AvatarUriUtil.DEFAULT_BACKGROUND_AVATAR;
                }
            }

            avatarType = AvatarUriUtil.getAvatarType(generatedUri);
            final int background = pickAvatarColor(generatedUri.isHierarchical()
                    ? AvatarUriUtil.getIdentifier(generatedUri) : null);
            if (AvatarUriUtil.TYPE_LETTER_TILE_URI.equals(avatarType)) {
                final String name = AvatarUriUtil.getName(generatedUri);
                bitmap = renderLetterTile(name, width, height, background);
            } else {
                bitmap = renderDefaultAvatar(width, height, background);
            }
        }
        return new DecodedImageResource(getKey(), bitmap, orientation);
    }

    private int pickAvatarColor(final String identifier) {
        final Resources resources = mContext.getResources();
        if (TextUtils.isEmpty(identifier)) {
            return resources.getColor(R.color.expressive_avatar_default);
        }
        // Use the same stable identifier-based tonal selection as Contacts.
        final int tone = (int) (Math.abs((long) identifier.hashCode()) % AVATAR_TONES.length);
        return resources.getColor(AVATAR_TONES[tone]);
    }

    private Bitmap renderDefaultAvatar(final int width, final int height,
            final int background) {
        final Bitmap bitmap = getBitmapPool().createOrReuseBitmap(width, height, background);
        final Canvas canvas = new Canvas(bitmap);
        final VectorDrawable defaultPerson = (VectorDrawable) ResourcesCompat.getDrawable(
                mContext.getResources(), R.drawable.ic_person_light, mContext.getTheme());
        float dstWidth = Math.min(defaultPerson.getIntrinsicWidth() * SCALING_FACTOR, width);
        float dstHeight = Math.min(defaultPerson.getIntrinsicHeight() * SCALING_FACTOR, height);

        canvas.translate((width - dstWidth) / 2, (height - dstHeight) / 2);
        defaultPerson.setBounds(0, 0, (int)dstWidth, (int)dstHeight);
        defaultPerson.draw(canvas);

        return bitmap;
    }

    private Bitmap renderLetterTile(final String name, final int width, final int height,
            final int background) {
        final int minOfWidthAndHeight = Math.min(width, height);
        final Bitmap bitmap = getBitmapPool().createOrReuseBitmap(width, height, background);
        final Resources resources = mContext.getResources();
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        // Keep generated initials readable on their Monet background.
        paint.setColor(resources.getColor(R.color.expressive_avatar_initial_text));
        final float letterToTileRatio = resources.getFraction(R.dimen.letter_to_tile_ratio, 1, 1);
        paint.setTextSize(letterToTileRatio * minOfWidthAndHeight);

        final String firstCharString = name.substring(0, 1).toUpperCase();
        final Canvas canvas = new Canvas(bitmap);
        drawOpticallyCenteredInitial(canvas, firstCharString, paint, width, height);

        return bitmap;
    }

    /**
     * Balance the horizontal ink mass while centering the vertical glyph bounds.
     * This runs only when generating an avatar on the media worker; the result is cached
     * by the existing avatar image cache.
     */
    private static void drawOpticallyCenteredInitial(final Canvas canvas, final String text,
            final Paint paint, final int width, final int height) {
        final Rect bounds = new Rect();
        paint.getTextBounds(text, 0, text.length(), bounds);
        float centerX = bounds.exactCenterX();
        final float centerY = bounds.exactCenterY();

        if (!bounds.isEmpty()) {
            // A small guard around the glyph includes the antialiased edge pixels.
            final int pad = 2;
            final int maskWidth = bounds.width() + 2 * pad;
            final int maskHeight = bounds.height() + 2 * pad;
            // Bound the transient allocation, including for unusually large avatar requests.
            if ((long) maskWidth * maskHeight <= 262144L) {
                final Bitmap mask = Bitmap.createBitmap(maskWidth, maskHeight,
                        Bitmap.Config.ARGB_8888);
                try {
                    final Canvas maskCanvas = new Canvas(mask);
                    final Paint maskPaint = new Paint(paint);
                    maskPaint.setColor(Color.WHITE);
                    maskPaint.setAlpha(255);
                    final float originX = pad - bounds.left;
                    final float originY = pad - bounds.top;
                    maskCanvas.drawText(text, originX, originY, maskPaint);

                    final int[] row = new int[maskWidth];
                    long totalAlpha = 0;
                    double weightedX = 0;
                    for (int y = 0; y < maskHeight; y++) {
                        mask.getPixels(row, 0, maskWidth, 0, y, maskWidth, 1);
                        for (int x = 0; x < maskWidth; x++) {
                            final int alpha = Color.alpha(row[x]);
                            totalAlpha += alpha;
                            weightedX += (x + .5) * alpha;
                        }
                    }
                    if (totalAlpha > 0) {
                        centerX = (float) (weightedX / totalAlpha - originX);
                    }
                } finally {
                    mask.recycle();
                }
            }
        }

        // Use the same font, size and foreground as before, changing only the baseline
        // position. Fractional coordinates also handle odd-sized avatar bitmaps.
        canvas.drawText(text, width / 2f - centerX, height / 2f - centerY, paint);
    }

    @Override
    public int getCacheId() {
        return BugleMediaCacheManager.AVATAR_IMAGE_CACHE;
    }
}
