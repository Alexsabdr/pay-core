package com.paycore.common;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Amounts are stored in minor units (kopecks) as long: no floating point errors and no rounding on the way.
 * This class only converts for humans.
 */
public final class Money {

    private Money() {}

    public static String format(long minor, String currency) {
        DecimalFormat format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.forLanguageTag("ru")));
        String sign = currency.equals("RUB") ? " ₽" : " " + currency;
        return format.format(BigDecimal.valueOf(minor, 2)) + sign;
    }
}
