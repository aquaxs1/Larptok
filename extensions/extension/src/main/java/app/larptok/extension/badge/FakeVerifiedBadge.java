package app.larptok.extension.badge;

import android.content.Context;

import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

import app.larptok.extension.LarptokApp;
import app.larptok.extension.LarptokLog;
import app.larptok.extension.LarptokSettings;
import app.larptok.extension.OwnUser;

/**
 * Shows TikTok's own blue verified badge next to your nickname on your own profile, on this phone
 * only. Called where the profile header and its title bar decide which badge to draw: the native
 * badge resource (or null) passes through {@link #badgeResource}. Nothing in TikTok's account or
 * user model is touched, so nothing TikTok logs or sends sees the badge.
 *
 * The header first reports the profile it draws ({@link #viewing}), then asks for the badge, on
 * the main thread, one call right after the other.
 */
@SuppressWarnings("unused")
public final class FakeVerifiedBadge {
    /** raw/icon_color_verified_badge on TikTok 47.4.3, used if the name lookup fails. */
    private static final int BLUE_BADGE_FALLBACK = 0x7f010625;
    private static final String PROFILE_COMMON_INFO = "com.ss.android.ugc.profile.platform.base.data.ProfileCommonInfo";

    /** Per header class: its no-argument getter returning ProfileCommonInfo (or MISSING). */
    private static final ConcurrentHashMap<Class<?>, Object> INFO_GETTERS = new ConcurrentHashMap<Class<?>, Object>();
    private static final Object MISSING = new Object();

    private static String viewedUid;
    private static int blueBadge;

    private FakeVerifiedBadge() {
    }

    public static boolean enabled() {
        return LarptokSettings.get(LarptokSettings.FAKE_VERIFIED, true);
    }

    /** The profile header about to draw: remember whose profile it shows. */
    public static void viewing(Object header) {
        viewedUid = null;
        try {
            if (header == null || !enabled()) return;
            Method getter = infoGetter(header.getClass());
            if (getter == null) return;
            Object info = getter.invoke(header);
            if (info == null) return;
            Object profile = info.getClass().getMethod("getUserProfileInfo").invoke(info);
            if (profile == null) return;
            Object uid = profile.getClass().getMethod("getUid").invoke(profile);
            viewedUid = uid instanceof String ? (String) uid : null;
        } catch (Throwable t) {
            LarptokLog.e("Could not read the shown profile", t);
        }
    }

    /**
     * TikTok's badge for the profile being drawn: kept when there is one (no second badge on a
     * really verified account), the blue badge on your own profile, otherwise none.
     */
    public static Integer badgeResource(Integer nativeBadge) {
        String viewed = viewedUid;
        viewedUid = null;
        if (nativeBadge != null) return nativeBadge;
        try {
            if (viewed == null || !enabled()) return null;
            if (!viewed.equals(OwnUser.id())) return null;
            return blueBadge();
        } catch (Throwable t) {
            LarptokLog.e("Could not choose the profile badge", t);
            return null;
        }
    }

    private static Method infoGetter(Class<?> type) {
        Object cached = INFO_GETTERS.get(type);
        if (cached == null) {
            cached = MISSING;
            for (Class<?> at = type; at != null && at != Object.class && cached == MISSING; at = at.getSuperclass()) {
                for (Method method : at.getDeclaredMethods()) {
                    if (method.getParameterTypes().length == 0
                            && PROFILE_COMMON_INFO.equals(method.getReturnType().getName())) {
                        method.setAccessible(true);
                        cached = method;
                        break;
                    }
                }
            }
            INFO_GETTERS.put(type, cached);
            if (cached == MISSING) LarptokLog.w("No profile info getter on " + type.getName());
        }
        return cached == MISSING ? null : (Method) cached;
    }

    private static Integer blueBadge() {
        if (blueBadge == 0) {
            Context context = LarptokApp.context();
            int id = context == null ? 0 : context.getResources()
                    .getIdentifier("icon_color_verified_badge", "raw", context.getPackageName());
            blueBadge = id != 0 ? id : BLUE_BADGE_FALLBACK;
        }
        return blueBadge;
    }
}
