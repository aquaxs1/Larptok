package app.larptok.extension.badge;

import android.content.Context;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

import app.larptok.extension.LarptokApp;
import app.larptok.extension.LarptokLog;
import app.larptok.extension.LarptokSettings;
import app.larptok.extension.OwnUser;
import app.larptok.extension.Reflect;

/**
 * Shows TikTok's own verified badge next to the nickname on a larp-verified profile (your own, or
 * one added from its share sheet), on this phone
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
            if (header == null) return;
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
            return VerifiedAccounts.isLarpVerified(viewed) ? blueBadge() : null;
        } catch (Throwable t) {
            LarptokLog.e("Could not choose the profile badge", t);
            return null;
        }
    }

    private static final String USERNAME_DATA = "com.ss.android.ugc.profile.business.ur.platform.UserNameData";
    /** The @username data whose customVerify is lent "Verified account" while it is drawn. */
    private static Object lentTo;

    /**
     * AccountUserNameProtocol starts drawing another account's @username. TikTok reads the
     * badge straight from its UserNameData.customVerify field, so for a larp-verified account
     * that field reads "Verified account" until {@link #endUsername}, which puts it back.
     * Only this screen's display data is touched, and only while it is drawn.
     */
    public static void beginUsername(Object header) {
        endUsername();
        try {
            String uid = uidOf(header);
            if (uid == null || uid.equals(OwnUser.id()) || !VerifiedAccounts.isLarpVerified(uid)) return;
            Object data = usernameData(header);
            if (data == null) return;
            Field verify = Reflect.field(data.getClass(), "customVerify");
            Field business = Reflect.field(data.getClass(), "enterpriseVerifyReason");
            if (verify == null) return;
            Object current = verify.get(data);
            Object reason = business != null ? business.get(data) : null;
            if (!isEmpty(current) || !isEmpty(reason)) return; // Really verified: leave it.
            verify.set(data, "Verified account");
            lentTo = data;
        } catch (Throwable t) {
            LarptokLog.e("Could not mark the @username verified", t);
        }
    }

    public static void endUsername() {
        Object data = lentTo;
        lentTo = null;
        if (data == null) return;
        try {
            Field verify = Reflect.field(data.getClass(), "customVerify");
            if (verify != null) verify.set(data, null);
        } catch (Throwable ignored) {
        }
    }

    private static boolean isEmpty(Object value) {
        return value == null || (value instanceof String && ((String) value).isEmpty());
    }

    /** The protocol's UserNameData, held in one of its (generic, so BizBaseData-typed) fields. */
    private static Object usernameData(Object header) throws Exception {
        for (Class<?> at = header.getClass(); at != null && at != Object.class; at = at.getSuperclass()) {
            for (Field field : at.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
                if (field.getType().isPrimitive()) continue;
                field.setAccessible(true);
                Object value = field.get(header);
                if (value != null && USERNAME_DATA.equals(value.getClass().getName())) return value;
            }
        }
        return null;
    }

    private static String uidOf(Object header) {
        try {
            if (header == null) return null;
            Method getter = infoGetter(header.getClass());
            if (getter == null) return null;
            Object info = getter.invoke(header);
            if (info == null) return null;
            Object profile = info.getClass().getMethod("getUserProfileInfo").invoke(info);
            if (profile == null) return null;
            Object uid = profile.getClass().getMethod("getUid").invoke(profile);
            return uid instanceof String ? (String) uid : null;
        } catch (Throwable t) {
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
