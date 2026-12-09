package com.splitbill.model;

public enum SplitType {
    /** Split evenly between the chosen participants. */
    EQUAL,
    /** Each share carries a percentage; percentages must total 100. */
    PERCENTAGE,
    /** Each share carries an exact amount; amounts must total the expense. */
    EXACT
}
