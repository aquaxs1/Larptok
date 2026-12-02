package app.larptok.extension.custom;

import android.app.Activity;
import android.content.res.TypedArray;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.SurfaceView;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import app.larptok.extension.LarptokApp;
import app.larptok.extension.LarptokSettings;

/**
 * Custom backgrounds for TikTok's screens. A {@link BackgroundView} sits at the bottom of every
 * window, and TikTok's large plain surfaces (the white or black areas of profile, inbox, lists)
 * are made transparent above it, so the chosen color, pattern, picture or video shows through.
 * Areas holding a video are left alone, so the feed looks as before. Choosing "Aus" puts every
 * surface back the way TikTok drew it.
 */
public final class Backgrounds {
    public static final String KEY_TYPE = "bg_type";
    public static final String KEY_COLOR = "bg_color";
    public static final String KEY_COLOR2 = "bg_color2";
    public static final String KEY_PATTERN = "bg_pattern";
    public static final String KEY_FILE = "bg_file";
    public static final String KEY_OPACITY = "bg_opacity";
    public static final String KEY_SCALE = "bg_scale";
    public static final String KEY_DX = "bg_dx";
    public static final String KEY_DY = "bg_dy";

    public static final String[] TYPES = {"none", "color", "pattern", "image", "video"};
    public static final String[] TYPE_LABELS = {"Aus (TikTok)", "Farbe", "Muster", "Bild oder GIF", "Video"};
    public static final String[] PATTERNS = {"dots", "stripes", "checker", "grid", "waves", "diagonal"};
    public static final String[] PATTERN_LABELS = {"Punkte", "Streifen", "Karo", "Raster", "Wellen", "Diagonal"};

    /** How often a window is checked for new TikTok surfaces at most. */
    private static final long SCAN_INTERVAL_MS = 250;
    /** A surface spans most of the width and a real part of the height; smaller ones are cards. */
    private static final float MIN_WIDTH = 0.8f;
    private static final float MIN_HEIGHT = 0.1f;

    private static final Map<Activity, BackgroundView> VIEWS = new WeakHashMap<Activity, BackgroundView>();
    private static final Map<View, Drawable> STRIPPED = new WeakHashMap<View, Drawable>();
    private static final Map<View, Boolean> WATCHED = new WeakHashMap<View, Boolean>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Backgrounds() {
    }

    public static String type() {
        return LarptokSettings.getString(KEY_TYPE, "none");
    }

    public static boolean active() {
        return !"none".equals(type());
    }

    public static int color() {
        return LarptokSettings.getInt(KEY_COLOR, 0xFF7B2FF7);
    }

    /** The pattern's ground. Unset, it follows TikTok's theme so TikTok's text stays readable. */
    public static int color2() {
        return LarptokSettings.getInt(KEY_COLOR2, darkMode() ? 0xFF161823 : 0xFFF1F1F2);
    }

    private static boolean darkMode() {
        try {
            int mode = LarptokApp.context().getResources().getConfiguration().uiMode
                    & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
            return mode == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        } catch (Throwable t) {
            return false;
        }
    }

    public static String pattern() {
        return LarptokSettings.getString(KEY_PATTERN, "dots");
    }

    /** 10 to 100. */
    public static int opacity() {
        return Math.max(10, Math.min(100, LarptokSettings.getInt(KEY_OPACITY, 100)));
    }

    public static float scale() {
        return Math.max(1f, Math.min(4f, LarptokSettings.getFloat(KEY_SCALE, 1f)));
    }

    /** Shift of the picture or video, in parts of the screen size (-1 to 1). */
    public static float dx() {
        return LarptokSettings.getFloat(KEY_DX, 0f);
    }

    public static float dy() {
        return LarptokSettings.getFloat(KEY_DY, 0f);
    }

    public static File file() {
        String name = LarptokSettings.getString(KEY_FILE, null);
        return name == null ? null : new File(dir(), name);
    }

    /** Where the chosen picture or video lives: files/larptok/background. */
    public static File dir() {
        File dir = new File(LarptokApp.context().getFilesDir(), "larptok/background");
        if (!dir.isDirectory()) dir.mkdirs();
        return dir;
    }

    /** Called whenever an activity is resumed: a background layer under its window's content. */
    public static void attach(Activity activity) {
        if (activity.getClass().getName().startsWith("app.larptok.")) return; // The Hub keeps its look.
        Window window = activity.getWindow();
        if (window == null || !(window.getDecorView() instanceof ViewGroup)) return;
        final ViewGroup root = (ViewGroup) window.getDecorView();
        BackgroundView view;
        synchronized (VIEWS) {
            view = VIEWS.get(activity);
        }
        if (view == null || view.getParent() != root) {
            view = new BackgroundView(activity);
            root.addView(view, 0, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            synchronized (VIEWS) {
                VIEWS.put(activity, view);
            }
        }
        view.reload();
        watch(root);
        scan(root);
    }

    /** A setting changed: every layer reloads and every window is scanned again. */
    public static void changed() {
        List<BackgroundView> views;
        synchronized (VIEWS) {
            views = new ArrayList<BackgroundView>(VIEWS.values());
        }
        for (BackgroundView view : views) {
            view.reload();
            if (view.getParent() instanceof ViewGroup) scan((ViewGroup) view.getParent());
        }
        if (!active()) restoreAll();
    }

    /** Rescans a window after TikTok lays it out, at most every SCAN_INTERVAL_MS. */
    private static void watch(final ViewGroup root) {
        if (WATCHED.containsKey(root)) return;
        WATCHED.put(root, Boolean.TRUE);
        final long[] last = {0};
        final boolean[] queued = {false};
        root.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                if (!active() || queued[0]) return;
                long wait = Math.max(0, last[0] + SCAN_INTERVAL_MS - SystemClock.uptimeMillis());
                queued[0] = true;
                MAIN.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        queued[0] = false;
                        last[0] = SystemClock.uptimeMillis();
                        scan(root);
                    }
                }, wait);
            }
        });
    }

    /** Makes the window's plain TikTok surfaces transparent (or puts them back when off). */
    static void scan(ViewGroup root) {
        if (!active()) return;
        int width = root.getWidth();
        int height = root.getHeight();
        if (width == 0 || height == 0) return;
        Set<Integer> surfaces = surfaceColors(root);
        Set<View> video = new HashSet<View>();
        findVideo(root, video, width, height);
        strip(root, root, surfaces, video, width, height);
    }

    private static Set<Integer> surfaceColors(View root) {
        Set<Integer> colors = new HashSet<Integer>();
        colors.add(0xFFFFFFFF);
        colors.add(0xFF000000);
        colors.add(0xFF121212);
        colors.add(0xFF161823);
        colors.add(0xFFF8F8F8);
        try {
            TypedArray attrs = root.getContext().obtainStyledAttributes(new int[]{android.R.attr.colorBackground,
                    android.R.attr.windowBackground});
            int background = attrs.getColor(0, 0);
            if (background != 0) colors.add(background | 0xFF000000);
            attrs.recycle();
        } catch (Throwable ignored) {
        }
        Drawable window = root.getBackground();
        if (window instanceof ColorDrawable) colors.add(((ColorDrawable) window).getColor() | 0xFF000000);
        return colors;
    }

    /**
     * Marks every view that holds a shown, large video surface (the feed's player), and its
     * ancestors. Hidden or small surfaces (previews, animations) do not count, else a whole
     * screen holding one would keep its color.
     */
    private static boolean findVideo(View view, Set<View> marked, int width, int height) {
        if (view.getVisibility() != View.VISIBLE || view instanceof BackgroundView) return false;
        boolean has = (view instanceof TextureView || view instanceof SurfaceView)
                && view.getWidth() >= width * 0.4f && view.getHeight() >= height * 0.25f;
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (findVideo(group.getChildAt(i), marked, width, height)) has = true;
            }
        }
        if (has) marked.add(view);
        return has;
    }

    private static void strip(View view, View root, Set<Integer> surfaces, Set<View> video, int width, int height) {
        if (view instanceof BackgroundView || view.getVisibility() == View.GONE) return;
        if (view != root && !video.contains(view)) {
            Drawable background = view.getBackground();
            int color = plainColor(background);
            if (color != 0) {
                if ((color >>> 24) >= 0xF0 && surfaces.contains(color | 0xFF000000)
                        && view.getWidth() >= width * MIN_WIDTH && view.getHeight() >= height * MIN_HEIGHT) {
                    STRIPPED.put(view, background);
                    view.setBackground(null);
                }
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) strip(group.getChildAt(i), root, surfaces, video, width, height);
        }
    }

    /** The single fill color of a plain background (color, or a one-color shape), else 0. */
    private static int plainColor(Drawable background) {
        if (background instanceof ColorDrawable) return ((ColorDrawable) background).getColor();
        if (android.os.Build.VERSION.SDK_INT >= 24 && background instanceof android.graphics.drawable.GradientDrawable) {
            android.graphics.drawable.GradientDrawable shape = (android.graphics.drawable.GradientDrawable) background;
            if (shape.getColors() != null) return 0; // A real gradient (TikTok's profile theme) stays.
            android.content.res.ColorStateList fill = shape.getColor();
            return fill == null ? 0 : fill.getDefaultColor();
        }
        return 0;
    }

    private static void restoreAll() {
        List<Map.Entry<View, Drawable>> entries = new ArrayList<Map.Entry<View, Drawable>>(STRIPPED.entrySet());
        for (Map.Entry<View, Drawable> entry : entries) {
            View view = entry.getKey();
            if (view != null && view.getBackground() == null) view.setBackground(entry.getValue());
        }
        STRIPPED.clear();
    }
}
