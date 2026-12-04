package com.nivaraone.nurse.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;

import com.nivaraone.nurse.R;

public class SwipeButton extends FrameLayout {

    public interface OnSwipeCompleteListener {
        void onSwipeComplete();
    }

    private FrameLayout trackLayout;
    private TextView tvText;
    private CardView thumbCard;
    private ImageView ivThumbIcon;

    private float initialTouchX;
    private float initialThumbX;
    private boolean isSwiping = false;
    private boolean isCompleted = false;

    private OnSwipeCompleteListener listener;
    private int trackColor = Color.parseColor("#1565C0");

    public SwipeButton(@NonNull Context context) {
        super(context);
        init(context);
    }

    public SwipeButton(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public SwipeButton(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        // Track layout
        trackLayout = new FrameLayout(context);
        LayoutParams trackParams = new LayoutParams(LayoutParams.MATCH_PARENT, dpToPx(52));
        trackLayout.setLayoutParams(trackParams);
        setTrackColor(trackColor);
        addView(trackLayout);

        // Center Text
        tvText = new TextView(context);
        LayoutParams textParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        textParams.gravity = Gravity.CENTER_VERTICAL;
        tvText.setLayoutParams(textParams);
        tvText.setPadding(dpToPx(52), 0, dpToPx(16), 0);
        tvText.setGravity(Gravity.CENTER);
        tvText.setText("Swipe to Confirm »");
        tvText.setTextColor(Color.WHITE);
        tvText.setTextSize(12.0f);
        tvText.setMaxLines(1);
        try {
            tvText.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(context, R.font.poppins_semibold));
        } catch (Exception ignored) {}
        trackLayout.addView(tvText);

        // Thumb Card
        thumbCard = new CardView(context);
        int thumbSize = dpToPx(44);
        int margin = dpToPx(4);
        LayoutParams thumbParams = new LayoutParams(thumbSize, thumbSize);
        thumbParams.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        thumbParams.leftMargin = margin;
        thumbCard.setLayoutParams(thumbParams);
        thumbCard.setRadius(dpToPx(22));
        thumbCard.setCardBackgroundColor(Color.WHITE);
        thumbCard.setCardElevation(dpToPx(3));

        ivThumbIcon = new ImageView(context);
        LayoutParams iconParams = new LayoutParams(dpToPx(22), dpToPx(22));
        iconParams.gravity = Gravity.CENTER;
        ivThumbIcon.setLayoutParams(iconParams);
        ivThumbIcon.setImageResource(R.drawable.ic_chevron_right);
        ivThumbIcon.setImageTintList(ColorStateList.valueOf(trackColor));
        thumbCard.addView(ivThumbIcon);

        trackLayout.addView(thumbCard);
    }

    public void setTrackColor(int color) {
        this.trackColor = color;
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setCornerRadius(dpToPx(26));
        shape.setColor(color);
        if (trackLayout != null) {
            trackLayout.setBackground(shape);
        }
        if (ivThumbIcon != null) {
            ivThumbIcon.setImageTintList(ColorStateList.valueOf(color));
        }
    }

    public void setText(String text) {
        if (tvText != null) {
            tvText.setText(text);
        }
    }

    public void setOnSwipeCompleteListener(OnSwipeCompleteListener listener) {
        this.listener = listener;
    }

    public void reset() {
        isCompleted = false;
        if (thumbCard != null) {
            thumbCard.animate()
                    .translationX(0)
                    .setDuration(200)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
        if (tvText != null) {
            tvText.animate()
                    .alpha(1.0f)
                    .setDuration(200)
                    .start();
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        // Intercept all touches on this layout when swiping so parent doesn't scroll
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (isCompleted) return false;

        int maxTranslation = getMaxTranslation();
        if (maxTranslation <= 0) return super.onTouchEvent(event);

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                performClick();
                int[] location = new int[2];
                thumbCard.getLocationOnScreen(location);
                float thumbLeftOnScreen = location[0];
                float touchX = event.getRawX();
                float thumbWidth = thumbCard.getWidth();

                // Accept touch anywhere on or near the thumb / track start
                if (touchX >= thumbLeftOnScreen - dpToPx(30) && touchX <= thumbLeftOnScreen + thumbWidth + dpToPx(40)) {
                    initialTouchX = touchX;
                    initialThumbX = thumbCard.getTranslationX();
                    isSwiping = true;

                    if (getParent() != null) {
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    return true;
                }
                return false;

            case MotionEvent.ACTION_MOVE:
                if (!isSwiping) return false;

                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }

                float deltaX = event.getRawX() - initialTouchX;
                float newTranslationX = initialThumbX + deltaX;

                if (newTranslationX < 0) newTranslationX = 0;
                if (newTranslationX > maxTranslation) newTranslationX = maxTranslation;

                thumbCard.setTranslationX(newTranslationX);

                float progress = newTranslationX / (float) maxTranslation;
                if (tvText != null) {
                    tvText.setAlpha(Math.max(0f, 1.0f - progress * 1.3f));
                }
                return true;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (!isSwiping) return false;
                isSwiping = false;

                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(false);
                }

                float currentTranslation = thumbCard.getTranslationX();
                if (currentTranslation >= maxTranslation * 0.80f) {
                    // Complete Swipe
                    isCompleted = true;
                    animateThumbTo(maxTranslation, () -> {
                        triggerHapticFeedback();
                        if (listener != null) {
                            listener.onSwipeComplete();
                        }
                    });
                } else {
                    // Released before 80% completion - reset back smoothly
                    reset();
                }
                return true;
        }

        return super.onTouchEvent(event);
    }

    private int getMaxTranslation() {
        int trackW = trackLayout.getWidth();
        int thumbW = thumbCard.getWidth();
        int margin = dpToPx(4);
        return Math.max(0, trackW - thumbW - (margin * 2));
    }

    private void animateThumbTo(float targetX, Runnable onEnd) {
        ValueAnimator anim = ValueAnimator.ofFloat(thumbCard.getTranslationX(), targetX);
        anim.setDuration(150);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(animation -> {
            float val = (float) animation.getAnimatedValue();
            thumbCard.setTranslationX(val);
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (onEnd != null) onEnd.run();
            }
        });
        anim.start();
    }

    private void triggerHapticFeedback() {
        try {
            Vibrator v = (Vibrator) getContext().getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    v.vibrate(50);
                }
            }
        } catch (Exception ignored) {}
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}
