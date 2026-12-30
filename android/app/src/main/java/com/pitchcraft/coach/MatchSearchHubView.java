package com.pitchcraft.coach;

import android.app.Activity;

/**
 * Resource-hub section of Match Search (split from
 * MatchSearchActivity for the god-file ceiling, Phase 2): every
 * registered resource by category with its next step, plus the
 * register-excluded user-files routes (Metrica) so exclusion stays
 * visible instead of becoming a dead end.
 */
final class MatchSearchHubView {

    interface Host {
        void heading(String text);
        void category(String text);
        void caption(String text);
        void row(String label, Runnable onClick);
        void startUserFileImport();
        void startSkillCornerImport(); // partial #3
    }

    private MatchSearchHubView() {}

    static void render(Activity activity, Host host, String pickedLabel,
                       String openQuery, boolean german) {
        host.heading(MatchLabExhibit.searchWord("hubLabel", german));
        host.caption(PersonalUsePolicy.LABEL);
        for (ResourceHub.Category c : ResourceHub.Category.values()) {
            host.category(ResourceHub.categoryTitle(c));
            for (ResourceHub.Resource r : ResourceHub.byCategory(c)) {
                final ResourceHub.Resource res = r;
                // Search-capable sources open a search for the
                // picked/last-searched match, not a homepage.
                String hubQuery = !pickedLabel.isEmpty() ? pickedLabel
                        : openQuery;
                String hubUrl = hubQuery.isEmpty() ? res.url
                        : ResourceHub.searchUrl(res.sourceId, hubQuery);
                host.row(res.label(), () -> ArticleWebActivity.open(activity,
                        hubUrl, res.title,
                        MatchSourceRegister.require(res.sourceId).name,
                        res.label()));
            }
        }
        for (UserImportRoutes.Route route : ResourceHub.userFileRoutes()) {
            final UserImportRoutes.Route r = route;
            host.row(r.label() + " ["
                            + ResourceHub.Wiring.USER_FILES.label + "]",
                    () -> {
                        if ("skillcorner-user-files".equals(r.id)) {
                            host.startSkillCornerImport();
                        } else {
                            host.startUserFileImport();
                        }
                    });
        }
    }
}
