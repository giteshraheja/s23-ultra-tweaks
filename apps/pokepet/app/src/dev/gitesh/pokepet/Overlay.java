package dev.gitesh.pokepet;

import android.animation.ValueAnimator;
import android.app.ActivityOptions;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The floating pet: drag anywhere, snaps to an edge, swipe/fling to an edge to tuck it away. Animates only while reacting. */
final class Overlay {
    private static final int A_OPEN = 0x7f0a0001, A_TUCK = 0x7f0a0002, A_SHOW = 0x7f0a0003, A_SET = 0x7f0a0004,
        A_YES = 0x7f0a0005, A_NO = 0x7f0a0006;
    private final Context ctx;
    private final WindowManager wm;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final float d;
    private final SharedPreferences p;

    private FrameLayout root;
    private ImageView img;
    private TextView badge, bubbleText;
    private LinearLayout bubble, choices;
    private Bolt bolt;
    private WindowManager.LayoutParams pp, bp, fp;
    private Drawable sprite;
    private ValueAnimator anim;
    private boolean attached, bubbleOn, boltOn, tucked, right, peeking;
    private float yf;
    private int S, W, H;
    Ev unread;

    Overlay(Context c) {
        ctx = c;
        wm = c.getSystemService(WindowManager.class);
        d = c.getResources().getDisplayMetrics().density;
        p = Prefs.get(c);
        right = !"L".equals(p.getString(Prefs.SIDE, "R"));
        yf = p.getFloat(Prefs.YF, 0.35f);
        tucked = p.getBoolean(Prefs.TUCKED, false);
        build();
    }

    private int dp(float v) { return Math.round(v * d); }

    private WindowManager.LayoutParams params(int w, int h, int flags, String title) {
        WindowManager.LayoutParams l = new WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        l.gravity = Gravity.TOP | Gravity.LEFT;
        l.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        l.setTitle(title);
        return l;
    }

    private void build() {
        S = dp(p.getInt(Prefs.SIZE, 64));
        root = new FrameLayout(ctx);
        img = new ImageView(ctx);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        img.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(img, new FrameLayout.LayoutParams(S, S));
        badge = new TextView(ctx);
        badge.setTextSize(11);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextColor(Color.WHITE);
        badge.setGravity(Gravity.CENTER);
        badge.setVisibility(View.GONE);
        badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int bs = dp(20);
        root.addView(badge, new FrameLayout.LayoutParams(bs, bs, Gravity.TOP | (right ? Gravity.LEFT : Gravity.RIGHT)));
        root.setOnTouchListener(new Drag());
        root.setFocusable(true);
        root.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        root.setAccessibilityDelegate(new A11y());
        pp = params(S, S, WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, "PokePet");

        bubble = new LinearLayout(ctx);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF7FFFFFF);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1.5f), 0xFFFFCB05);
        bubble.setBackground(bg);
        bubble.setElevation(dp(4));
        bubble.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        bubbleText = new TextView(ctx);
        bubbleText.setTextSize(13);
        bubbleText.setTextColor(0xFF1B1B1F);
        bubbleText.setMaxLines(3);
        bubbleText.setEllipsize(TextUtils.TruncateAt.END);
        bubbleText.setMaxWidth(dp(250));
        bubble.addView(bubbleText);
        choices = new LinearLayout(ctx);
        choices.setOrientation(LinearLayout.HORIZONTAL);
        choices.setVisibility(View.GONE);
        bubble.addView(choices);
        bubble.setOnClickListener(v -> openUnread());
        bp = params(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, 0, "PokePet bubble");

        bolt = new Bolt(ctx);
        bolt.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int fs = Math.round(S * 2.4f);
        fp = params(fs, fs, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, "PokePet bolt");
        setPet(p.getInt(Prefs.DEX, 25), p.getBoolean(Prefs.SHINY, false));
    }

    void setPet(int dex, boolean shiny) {
        stopAnim.run();
        Drawable dr = Pets.load(ctx, dex, shiny);
        if (dr == null) dr = Pets.load(ctx, 25, false);
        sprite = dr;
        img.setImageDrawable(dr);
        describe();
    }

    private void describe() {
        String n = Pets.name(p.getInt(Prefs.DEX, 25));
        String s = n + ", Claude pet" + (tucked && !peeking ? ", tucked at the edge" : "");
        if (unread != null) s += ". " + unread.label() + (Ev.INPUT.equals(unread.state) ? " needs you: " : " replied: ") + unread.text;
        root.setContentDescription(s);
    }

    void rebuildIfSizeChanged() {
        if (S == dp(p.getInt(Prefs.SIZE, 64))) return;
        boolean was = attached;
        detach();
        build();
        if (was) attach();
    }

    // ---- window placement ----
    private void measureScreen() {
        Rect r = wm.getCurrentWindowMetrics().getBounds();
        W = r.width();
        H = r.height();
    }

    private int visX() { return right ? W - S - dp(2) : dp(2); }
    private int tuckX() { return right ? W - Math.round(S * 0.40f) : -Math.round(S * 0.60f); }
    private int yMin() { return dp(36); }
    private int yMax() { return H - S - dp(56); }
    private int yPos() { return clampY(Math.round(yMin() + yf * (yMax() - yMin()))); }
    private int clampY(int y) { return Math.max(yMin(), Math.min(yMax(), y)); }

    boolean isAttached() { return attached; }
    boolean isTucked() { return tucked; }

    void attach() {
        if (attached) return;
        if (landscapeHidden()) return;
        measureScreen();
        pp.x = tucked ? tuckX() : visX();
        pp.y = yPos();
        placeBadge();
        try { wm.addView(root, pp); attached = true; } catch (Throwable t) { attached = false; }
        restAlpha(false);
        describe();
    }

    void detach() {
        hideBubble();
        hideBolt();
        if (anim != null) anim.cancel();
        stopAnim.run();
        if (attached) try { wm.removeViewImmediate(root); } catch (Throwable ignored) {}
        attached = false;
    }

    private boolean landscapeHidden() {
        return p.getBoolean(Prefs.LANDSCAPE_HIDE, true)
            && ctx.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    void onConfig() {
        if (!p.getBoolean(Prefs.SHOW, true)) return;
        if (landscapeHidden()) { detach(); return; }
        if (!attached) { attach(); return; }
        measureScreen();
        pp.x = tucked && !peeking ? tuckX() : visX();
        pp.y = yPos();
        update();
        if (bubbleOn) placeBubble();
    }

    private void update() {
        if (attached) try { wm.updateViewLayout(root, pp); } catch (Throwable ignored) {}
    }

    private void placeBadge() {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) badge.getLayoutParams();
        lp.gravity = Gravity.TOP | (right ? Gravity.LEFT : Gravity.RIGHT);
        badge.setLayoutParams(lp);
    }

    /** Resting look: tucked = faded; idle for 30 min with nothing unread = dimmed ("sleeping"). */
    private float restingAlpha() {
        if (tucked && !peeking) return 0.75f;
        boolean idle = unread == null && System.currentTimeMillis() - Usage.last(ctx) > Usage.IDLE_MS;
        return idle ? 0.82f : 1f;
    }

    private void restAlpha(boolean animate) {
        float a = restingAlpha();
        if (animate) root.animate().alpha(a).setDuration(300); else root.setAlpha(a);
    }

    private void slideTo(int x, Runnable end) {
        if (anim != null) anim.cancel();
        final int from = pp.x;
        final float a0 = root.getAlpha();
        final float a1 = restingAlpha();
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(240);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            pp.x = Math.round(from + (x - from) * f);
            root.setAlpha(a0 + (a1 - a0) * f);
            update();
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) { if (end != null) end.run(); }
        });
        anim.start();
    }

    private void save() {
        p.edit().putString(Prefs.SIDE, right ? "R" : "L").putFloat(Prefs.YF, yf).putBoolean(Prefs.TUCKED, tucked).apply();
    }

    void setTucked(boolean t) {
        tucked = t;
        peeking = false;
        h.removeCallbacks(tuckBack);
        if (t) hideBubble();
        save();
        describe();
        if (attached) slideTo(t ? tuckX() : visX(), null);
    }

    /** "Call pet" icon / tile: show, untuck, wave. */
    void bringBack() {
        if (!attached) attach();
        if (!attached) return;
        if (tucked) setTucked(false);
        play(2000);
        showBubble(Pets.cry(p.getInt(Prefs.DEX, 25)), null, 1600);
    }

    // ---- reactions ----
    private final Runnable stopAnim = () -> {
        if (sprite instanceof AnimatedImageDrawable) ((AnimatedImageDrawable) sprite).stop();
    };

    void play(long ms) {
        if (!attached) return;
        if (sprite instanceof AnimatedImageDrawable) {
            AnimatedImageDrawable a = (AnimatedImageDrawable) sprite;
            a.setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE);
            a.start();
            h.removeCallbacks(stopAnim);
            h.postDelayed(stopAnim, ms);
        }
        hop(2);
    }

    private void hop(int n) {
        if (n <= 0) return;
        img.animate().translationY(-S * 0.14f).setDuration(140).withEndAction(() ->
            img.animate().translationY(0).setDuration(160).withEndAction(() -> hop(n - 1)));
    }

    /** Thunderbolt burst around the pet, coloured by today's usage (red for questions). */
    private void thunder(boolean ask) {
        if (!attached || !p.getBoolean(Prefs.BOLT, true)) return;
        int fs = fp.width;
        fp.x = visX() + S / 2 - fs / 2;
        fp.y = pp.y + S / 2 - fs / 2;
        if (!boltOn) try { wm.addView(bolt, fp); boltOn = true; } catch (Throwable t) { return; }
        else try { wm.updateViewLayout(bolt, fp); } catch (Throwable ignored) {}
        bolt.play(Usage.color(ctx, ask), ask ? 3 : 2, () -> h.post(this::hideBolt));
    }

    private void hideBolt() {
        bolt.cancel();
        if (boltOn) try { wm.removeViewImmediate(bolt); } catch (Throwable ignored) {}
        boltOn = false;
    }

    private void buzz(boolean ask) {
        if (!p.getBoolean(Prefs.HAPTIC, true)) return;
        try {
            Vibrator v = ctx.getSystemService(Vibrator.class);
            v.vibrate(ask ? VibrationEffect.createWaveform(new long[]{0, 30, 70, 30}, -1) : VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK));
        } catch (Throwable ignored) {}
    }

    private final Runnable tuckBack = () -> {
        if (peeking && tucked && !bubbleOn) { peeking = false; slideTo(tuckX(), null); describe(); }
    };

    private final Runnable bubbleOff = () -> { hideBubble(); if (peeking) h.postDelayed(tuckBack, 400); };

    /** quiet = the user is looking at the source app already: just a hop. */
    void react(Ev ev, boolean quiet) {
        if (!attached) return;
        if (Ev.WORKING.equals(ev.state)) {
            if (unread == null) { setBadge("…", 0xFF6E6E78); restAlpha(true); }
            return;
        }
        if (quiet) {
            unread = null;
            setBadge(null, 0);
            restAlpha(true);
            play(1500);
            describe();
            return;
        }
        unread = ev;
        boolean input = Ev.INPUT.equals(ev.state);
        setBadge(input ? "⚡" : "✓", input ? Usage.ASK : 0xFF2F9E44);
        if (tucked) { peeking = true; slideTo(visX(), null); }
        else restAlpha(true);
        play(3600);
        h.postDelayed(() -> thunder(input), tucked ? 260 : 0);
        buzz(input);
        SpannableStringBuilder sb = new SpannableStringBuilder();
        sb.append(input ? ev.label() + " needs you" : ev.label());
        sb.setSpan(new StyleSpan(Typeface.BOLD), 0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        String body = ev.text.isEmpty() ? (input ? "Waiting for your answer" : "Reply ready") : ev.text;
        sb.append("\n").append(body);
        long ms = ev.hasChoice() ? 10 * 60_000L : p.getInt(Prefs.BUBBLE_SEC, 8) * 1000L;
        showBubble(sb, ev, ms);
        describe();
    }

    void clearIf(String key) {
        if (unread != null && key != null && key.equals(unread.key)) clearUnread();
    }

    void answered(String id) {
        if (unread != null && id.equals(unread.ask)) clearUnread();
    }

    private void clearUnread() {
        unread = null;
        setBadge(null, 0);
        hideBubble();
        restAlpha(true);
        describe();
        if (peeking) h.postDelayed(tuckBack, 300);
    }

    private void setBadge(String t, int color) {
        if (t == null) { badge.setVisibility(View.GONE); return; }
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        g.setStroke(dp(1.5f), Color.WHITE);
        badge.setBackground(g);
        badge.setText(t);
        badge.setVisibility(View.VISIBLE);
    }

    private Button choice(String label, int bg, int fg, View.OnClickListener l) {
        Button b = new Button(ctx);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(fg);
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(dp(24));
        b.setBackground(g);
        b.setMinWidth(dp(64));
        b.setMinimumWidth(dp(64));
        b.setMinHeight(dp(48));
        b.setMinimumHeight(dp(48));
        b.setPadding(dp(14), 0, dp(14), 0);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(48));
        lp.setMargins(0, dp(8), dp(8), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private void fillChoices(Ev ev) {
        choices.removeAllViews();
        if (ev == null || !ev.hasChoice()) { choices.setVisibility(View.GONE); return; }
        if (ev.ask != null) {
            final String id = ev.ask;
            choices.addView(choice("Yes", 0xFF2F9E44, Color.WHITE, v -> Answer.send(ctx, id, "allow")));
            choices.addView(choice("No", 0xFFE03131, Color.WHITE, v -> Answer.send(ctx, id, "deny")));
        } else {
            int k = 0;
            for (Notification.Action a : ev.actions) {
                if (a.getRemoteInputs() != null || a.actionIntent == null || k++ >= 3) continue;
                final PendingIntent pi = a.actionIntent;
                choices.addView(choice(String.valueOf(a.title), 0xFFFFCB05, 0xFF1B1B1F, v -> { sendPi(pi); clearUnread(); }));
            }
        }
        choices.setVisibility(choices.getChildCount() > 0 ? View.VISIBLE : View.GONE);
    }

    private void showBubble(CharSequence text, Ev ev, long ms) {
        bubbleText.setText(text);
        fillChoices(ev);
        if (!bubbleOn) {
            placeBubble();
            try { wm.addView(bubble, bp); bubbleOn = true; } catch (Throwable ignored) {}
        } else placeBubble();
        h.removeCallbacks(bubbleOff);
        h.postDelayed(bubbleOff, ms);
    }

    private void placeBubble() {
        bubble.measure(View.MeasureSpec.makeMeasureSpec(dp(274), View.MeasureSpec.AT_MOST), View.MeasureSpec.UNSPECIFIED);
        int bw = bubble.getMeasuredWidth(), bh = bubble.getMeasuredHeight();
        int px = visX();
        bp.x = right ? px - bw - dp(4) : px + S + dp(4);
        bp.y = Math.max(dp(30), Math.min(H - bh - dp(60), pp.y + S / 2 - bh / 2));
        if (bubbleOn) try { wm.updateViewLayout(bubble, bp); } catch (Throwable ignored) {}
    }

    void hideBubble() {
        h.removeCallbacks(bubbleOff);
        if (bubbleOn) try { wm.removeViewImmediate(bubble); } catch (Throwable ignored) {}
        bubbleOn = false;
    }

    private boolean sendPi(PendingIntent pi) {
        try {
            ActivityOptions o = ActivityOptions.makeBasic();
            try { o.setPendingIntentBackgroundActivityStartMode(Build.VERSION.SDK_INT >= 36 ? 3 : ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED); }
            catch (Throwable t) { o.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED); }
            pi.send(ctx, 0, null, null, null, null, o.toBundle());
            return true;
        } catch (Throwable t) { return false; }
    }

    void openUnread() {
        Ev ev = unread;
        if (ev != null && ev.ask != null) Answer.send(ctx, ev.ask, "terminal"); // answer it in Termux instead
        clearUnread();
        Chip.clear(ctx);
        if (ev == null) return;
        boolean ok = ev.open != null && sendPi(ev.open);
        if (!ok && ev.pkg != null) {
            Intent i = ctx.getPackageManager().getLaunchIntentForPackage(ev.pkg);
            if (i != null) try { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); ctx.startActivity(i); } catch (Throwable ignored) {}
        }
    }

    private void tap() {
        if (tucked && !peeking) {
            setTucked(false);
            if (unread != null) react(unread, false);
            return;
        }
        if (unread != null) { openUnread(); return; }
        play(2400);
        showBubble(Pets.cry(p.getInt(Prefs.DEX, 25)), null, 1800);
    }

    private void openSettings() {
        hideBubble();
        Intent i = new Intent(ctx, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try { ctx.startActivity(i); } catch (Throwable ignored) {}
    }

    /** TalkBack: tap = open/bring out; actions for tuck, settings, Yes/No. */
    private final class A11y extends View.AccessibilityDelegate {
        @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(host, info);
            info.setClassName(Button.class.getName());
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK,
                tucked && !peeking ? "bring the pet out" : unread != null ? "open " + unread.label() : "say hi"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK, "open pet settings"));
            if (unread != null) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(A_OPEN, "Open " + unread.label()));
            if (unread != null && unread.ask != null) {
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(A_YES, "Answer Yes"));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(A_NO, "Answer No"));
            }
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(tucked ? A_SHOW : A_TUCK, tucked ? "Bring out from the edge" : "Tuck away at the edge"));
            info.addAction(new AccessibilityNodeInfo.AccessibilityAction(A_SET, "Pet settings"));
        }

        @Override public boolean performAccessibilityAction(View host, int action, Bundle args) {
            if (action == AccessibilityNodeInfo.ACTION_CLICK) { tap(); return true; }
            if (action == AccessibilityNodeInfo.ACTION_LONG_CLICK || action == A_SET) { openSettings(); return true; }
            if (action == A_OPEN) { openUnread(); return true; }
            if (action == A_TUCK) { setTucked(true); return true; }
            if (action == A_SHOW) { setTucked(false); return true; }
            if ((action == A_YES || action == A_NO) && unread != null && unread.ask != null) {
                Answer.send(ctx, unread.ask, action == A_YES ? "allow" : "deny");
                return true;
            }
            return super.performAccessibilityAction(host, action, args);
        }
    }

    private final class Drag implements View.OnTouchListener {
        float rx, ry; int sx, sy; boolean moved, longDone;
        VelocityTracker vt;
        final int slop = ViewConfiguration.get(ctx).getScaledTouchSlop();
        final Runnable lp = () -> { if (!moved) { longDone = true; root.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); openSettings(); } };

        @Override public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (anim != null) anim.cancel();
                    h.removeCallbacks(tuckBack);
                    rx = e.getRawX(); ry = e.getRawY(); sx = pp.x; sy = pp.y;
                    moved = false; longDone = false;
                    vt = VelocityTracker.obtain(); vt.addMovement(e);
                    h.postDelayed(lp, ViewConfiguration.getLongPressTimeout() + 100);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (vt != null) vt.addMovement(e);
                    float dx = e.getRawX() - rx, dy = e.getRawY() - ry;
                    if (!moved && Math.hypot(dx, dy) > slop) { moved = true; h.removeCallbacks(lp); hideBubble(); hideBolt(); root.setAlpha(1f); }
                    if (moved) {
                        pp.x = Math.round(sx + dx);
                        pp.y = clampY(Math.round(sy + dy));
                        update();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    h.removeCallbacks(lp);
                    float vx = 0;
                    if (vt != null) { vt.addMovement(e); vt.computeCurrentVelocity(1000); vx = vt.getXVelocity(); vt.recycle(); vt = null; }
                    if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) { settle(0); return true; }
                    if (!moved) { if (!longDone) { v.performClick(); tap(); } return true; }
                    settle(vx);
                    return true;
            }
            return false;
        }

        private void settle(float vx) {
            measureScreen();
            float fling = 1100 * d; // px/s
            int cx = pp.x + S / 2;
            boolean newRight, tuck;
            if (Math.abs(vx) > fling) { newRight = vx > 0; tuck = true; }        // swipe toward an edge = hide
            else {
                newRight = cx > W / 2;
                tuck = pp.x < -S * 0.25f || pp.x > W - S * 0.75f;              // dragged past the edge = hide
            }
            if (newRight != right) { right = newRight; placeBadge(); }
            yf = (pp.y - yMin()) / (float) Math.max(1, yMax() - yMin());
            tucked = tuck;
            peeking = false;
            save();
            describe();
            slideTo(tuck ? tuckX() : visX(), null);
        }
    }
}
