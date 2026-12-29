package hook.HyperBackscreen.common;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;

/** 小米背屏中心内置来电卡片和系统电话的四个按钮。 */
public final class RearCallButtons {
    private RearCallButtons() {}

    public static final String PHONE_PACKAGE = "com.android.incallui";
    private static final String ACTION = PHONE_PACKAGE + ".ACTION_REAR_";
    private static final String TEMPLATE_SHA256 =
            "67b2170a1241afedab6a19b72491cf551b65e3fe9aa45c9816a05e78d3f20ca4";

    public static boolean affected(long version) {
        return version == 426121015L;
    }

    public static boolean isPhonePath(String path, int userId) {
        return userId >= 0 && ("/data/system/theme_magic/users/" + userId
                + "/subscreencenter/smart_assistant/phone").equals(path);
    }

    /** 只认该版系统自带的完整模板。模板热更新后交回宿主处理。 */
    public static boolean matchesTemplate(File file) throws Exception {
        if (file.length() != 201701L || !file.getAbsolutePath().equals(file.getCanonicalPath())) return false;
        try (InputStream input = Files.newInputStream(file.toPath())) {
            return matchesTemplate(input);
        }
    }

    public static boolean matchesTemplate(InputStream input) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] buffer = new byte[8192];
        for (int n; (n = input.read(buffer)) != -1; ) digest.update(buffer, 0, n);
        return TEMPLATE_SHA256.equals(HexFormat.of().formatHex(digest.digest()));
    }

    public static String action(String button, double state) {
        if ("onAnswer".equals(button) && state == 0) return ACTION + "ANSWER_INCOMING_CALL";
        if ("onEnd".equals(button) && state == 0) return ACTION + "REJECT_INCOMING_CALL";
        if ("onEnd".equals(button) && state == 1) return ACTION + "HANG_UP_CALL";
        if ("onSpeaker".equals(button) && state == 1) return ACTION + "SPEAKER";
        return null;
    }
}
