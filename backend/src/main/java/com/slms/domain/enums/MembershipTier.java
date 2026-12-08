package com.slms.domain.enums;

public enum MembershipTier {
    UG(3, 14),
    PG(5, 21),
    FACULTY(10, 30);

    private final int defaultLoanLimit;
    private final int defaultLoanDays;

    MembershipTier(int defaultLoanLimit, int defaultLoanDays) {
        this.defaultLoanLimit = defaultLoanLimit;
        this.defaultLoanDays = defaultLoanDays;
    }

    public int defaultLoanLimit() {
        return defaultLoanLimit;
    }

    public int defaultLoanDays() {
        return defaultLoanDays;
    }

    /** Settings key, e.g. loan.limit.UG - values are overridable at runtime. */
    public String limitSettingKey() {
        return "loan.limit." + name();
    }

    public String daysSettingKey() {
        return "loan.days." + name();
    }
}
