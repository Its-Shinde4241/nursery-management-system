package com.app.nurseryServer.Service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class TaxEngine {
    private final String sellerState;

    public TaxEngine(@Value("${tax.seller-state:MAHARASHTRA}") String sellerState) {
        this.sellerState = normalize(sellerState);
    }

    public TaxBreakdown calculate(BigDecimal taxableAmount, BigDecimal rate, String buyerState) {
        BigDecimal tax = taxableAmount.multiply(rate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        boolean intraState = sellerState.equals(normalize(buyerState));
        BigDecimal half = tax.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
        return intraState
                ? new TaxBreakdown(rate, half, half, BigDecimal.ZERO, tax, "CGST + SGST")
                : new TaxBreakdown(rate, BigDecimal.ZERO, BigDecimal.ZERO, tax, tax, "IGST");
    }

    private String normalize(String state) {
        return state == null ? "" : state.trim().toUpperCase();
    }

    public record TaxBreakdown(
            BigDecimal rate,
            BigDecimal cgst,
            BigDecimal sgst,
            BigDecimal igst,
            BigDecimal total,
            String type
    ) {}
}
