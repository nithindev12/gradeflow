package com.gradeflow.ui.components;

import com.gradeflow.model.ResultStatus;
import com.gradeflow.ui.theme.Theme;

/**
 * Shows PASS (green, tick), FAIL (red, cross) or INCOMPLETE (amber, clock).
 * Text and icon carry the meaning, not colour alone.
 */
public class ResultBadgeRenderer extends BadgeTableCellRenderer {

    @Override
    protected BadgeStyle styleFor(Object value) {
        if (!(value instanceof ResultStatus status)) {
            return null;
        }
        return switch (status) {
            case PASS -> new BadgeStyle("PASS", Theme.SUCCESS, Theme.SUCCESS_SOFT, IconType.CHECK);
            case FAIL -> new BadgeStyle("FAIL", Theme.DANGER, Theme.DANGER_SOFT, IconType.CLOSE);
            case INCOMPLETE -> new BadgeStyle("INCOMPLETE", Theme.WARNING, Theme.WARNING_SOFT, IconType.CLOCK);
        };
    }

    /** Convenience for non-table use, e.g. the details panel. */
    public static void apply(BadgeLabel badge, ResultStatus status) {
        switch (status) {
            case PASS -> badge.setBadge("PASS", Theme.SUCCESS, Theme.SUCCESS_SOFT, IconType.CHECK);
            case FAIL -> badge.setBadge("FAIL", Theme.DANGER, Theme.DANGER_SOFT, IconType.CLOSE);
            case INCOMPLETE -> badge.setBadge("INCOMPLETE", Theme.WARNING, Theme.WARNING_SOFT, IconType.CLOCK);
        }
    }

    /** A new badge showing {@code status}. */
    public static BadgeLabel badge(ResultStatus status) {
        BadgeLabel badge = new BadgeLabel("", Theme.SUCCESS, Theme.SUCCESS_SOFT);
        apply(badge, status);
        return badge;
    }
}
