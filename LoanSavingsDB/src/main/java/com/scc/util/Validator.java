package com.scc.util;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/** Input validation used by the console screens. Every method returns null when the value is fine, or an error message. */
public class Validator {

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PH_PHONE = Pattern.compile("^(09|\\+639)\\d{9}$");
    private static final Pattern TIN = Pattern.compile("^\\d{3}-?\\d{3}-?\\d{3}(-?\\d{3,5})?$");

    public static String username(String v) {
        return v.length() >= 6 ? null : "Username must be at least 6 characters.";
    }

    public static String password(String v) {
        if (v.length() < 8) return "Password must be at least 8 characters.";
        if (!v.matches(".*[A-Z].*")) return "Password needs at least one uppercase letter.";
        if (!v.matches(".*[a-z].*")) return "Password needs at least one lowercase letter.";
        if (!v.matches(".*\\d.*")) return "Password needs at least one number.";
        if (!v.matches(".*[^A-Za-z0-9].*")) return "Password needs at least one special character (e.g. ! @ # $).";
        return null;
    }

    public static String email(String v) {
        return EMAIL.matcher(v).matches() ? null : "Enter a valid email address (e.g. name@mail.com).";
    }

    public static String phPhone(String v) {
        return PH_PHONE.matcher(v).matches() ? null : "Enter a valid PH number: 09XXXXXXXXX or +639XXXXXXXXX.";
    }

    public static String tin(String v) {
        return TIN.matcher(v).matches() ? null : "Enter a valid TIN (e.g. 123-456-789-000).";
    }

    /** Birthday as yyyy-MM-dd, in the past, and the person must be at least 18 years old. */
    public static String birthday(String v) {
        try {
            LocalDate d = LocalDate.parse(v);
            if (age(d) < 18) return "You must be at least 18 years old to register.";
            if (age(d) > 100) return "Please check the birthday.";
            return null;
        } catch (DateTimeParseException e) {
            return "Use the format yyyy-MM-dd (e.g. 1995-08-20).";
        }
    }

    public static int age(LocalDate birthday) {
        return Period.between(birthday, LocalDate.now()).getYears();
    }

    public static String positiveNumber(String v) {
        try {
            return Double.parseDouble(v) > 0 ? null : "Enter an amount greater than 0.";
        } catch (NumberFormatException e) {
            return "Enter a valid number.";
        }
    }

    /** Turns a database error into a short readable message (keeps only the rule text). */
    public static String clean(Exception e) {
        String msg = e.getMessage() == null ? e.toString() : e.getMessage();
        if (e instanceof SQLException) {
            int open = msg.indexOf('(');
            if (open >= 0 && msg.endsWith(")")) msg = msg.substring(open + 1, msg.length() - 1);
            if (msg.startsWith("CHECK constraint failed")) msg = "The value is not allowed (" + msg + ")";
            if (msg.contains("UNIQUE constraint failed")) msg = "That record already exists (" + msg + ")";
        }
        return msg;
    }
}
