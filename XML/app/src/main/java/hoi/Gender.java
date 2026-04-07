package hoi;

public enum Gender {
    MALE,
    FEMALE,
    UNKNOWN;

    public static Gender parse(String value) {
        if (value == null) return UNKNOWN;
        value = value.trim().toLowerCase();
        if (value.startsWith("m") || value.equals("male")) return MALE;
        if (value.startsWith("f") || value.equals("female") || value.startsWith("w")) return FEMALE;
        return UNKNOWN;
    }
}
