package com.campusflow.registration;

import java.util.List;

final class RegistrantCsv {

    private RegistrantCsv() {
    }

    static String write(List<RegistrantResponse> registrants) {
        StringBuilder csv = new StringBuilder("fullName,email,registeredAt\r\n");
        for (RegistrantResponse registrant : registrants) {
            csv.append(cell(registrant.fullName())).append(',')
                    .append(cell(registrant.email())).append(',')
                    .append(registrant.registeredAt()).append("\r\n");
        }
        return csv.toString();
    }

    private static String cell(String value) {
        // Spreadsheets run cells starting with these characters as formulas. A leading ' turns them into text.
        String safe = !value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0 ? "'" + value : value;
        return '"' + safe.replace("\"", "\"\"") + '"';
    }
}
