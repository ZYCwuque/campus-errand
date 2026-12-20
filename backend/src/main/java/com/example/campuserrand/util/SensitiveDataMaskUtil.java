package com.example.campuserrand.util;

/**
 * 敏感信息脱敏工具。
 *
 * 手机号、学号等信息不能在任务大厅或无关用户视角中完整展示。
 * 该工具只负责字符串脱敏，具体“谁能看完整值”的权限判断放在订单服务和控制器中。
 */
public final class SensitiveDataMaskUtil {
    private SensitiveDataMaskUtil() {
    }

    /**
     * 手机号脱敏：保留前三位和后四位，列表页和管理员普通查看场景都可以复用。
     */
    public static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) return "";
        String value = phone.trim();
        if (value.length() < 7) return "****";
        return value.substring(0, 3) + "****" + value.substring(value.length() - 4);
    }

    /**
     * 学号脱敏：保留入学年份或前缀信息，隐藏中间主体编号。
     */
    public static String maskStudentNo(String studentNo) {
        if (studentNo == null || studentNo.isBlank()) return "";
        String value = studentNo.trim();
        if (value.length() <= 6) return value.substring(0, Math.min(2, value.length())) + "****";
        return value.substring(0, 4) + "****" + value.substring(value.length() - 2);
    }

}
