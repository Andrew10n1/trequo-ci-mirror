package com.pitchcraft.coach;

/**
 * Phase 4 predict-commit-reveal UI chrome strings, EN/DE. Prompt/modelAnswer
 * content stays German-primary as authored (spec step 7: content language
 * labelled, no in-app machine translation); only the chrome around it
 * localises.
 *
 * <p>Single source is the resource files
 * {@code res/values/quiz_predict_strings.xml} (EN),
 * {@code res/values-en/quiz_predict_strings.xml} (EN) and
 * {@code res/values-de/quiz_predict_strings.xml} (DE); these constants are
 * only the typed handles the UI code reads. The former in-code EN/DE table
 * mirrored the XML key-for-key and has been deleted so the two cannot drift.
 */
final class QuizPredictStrings {
    private QuizPredictStrings() {
    }

    static final int HEADING = R.string.quiz_predict_heading;
    static final int CONTENT_LANGUAGE = R.string.quiz_predict_content_language;
    static final int COMMIT_LABEL = R.string.quiz_predict_commit_label;
    static final int COMMIT_HINT = R.string.quiz_predict_commit_hint;
    static final int COMMIT_BUTTON = R.string.quiz_predict_commit_button;
    static final int COMMIT_EMPTY = R.string.quiz_predict_commit_empty;
    static final int COMMITTED_HEADING = R.string.quiz_predict_committed_heading;
    static final int COMMITTED_NOTE = R.string.quiz_predict_committed_note;
    static final int REVEAL_BUTTON = R.string.quiz_predict_reveal_button;
    static final int REVEAL_HEADING = R.string.quiz_predict_reveal_heading;
    static final int CHECK_NEEDED = R.string.quiz_predict_check_needed;
    static final int BLOCKER = R.string.quiz_predict_blocker;
    static final int SYNTHESIS_LABEL = R.string.quiz_predict_synthesis_label;
    static final int QUOTE_LABEL = R.string.quiz_predict_quote_label;
    static final int SOURCE_BUTTON = R.string.quiz_predict_source_button;
    static final int EDIT_LABEL = R.string.quiz_predict_edit_label;
    static final int EDIT_BUTTON = R.string.quiz_predict_edit_button;
    static final int EDIT_SAVED = R.string.quiz_predict_edit_saved;
    static final int SELF_HEADING = R.string.quiz_predict_self_heading;
    static final int SELF_NOTE = R.string.quiz_predict_self_note;
    static final int SELF_MATCHED = R.string.quiz_predict_self_matched;
    static final int SELF_PARTLY = R.string.quiz_predict_self_partly;
    static final int SELF_MISSED = R.string.quiz_predict_self_missed;
    static final int SELF_SELECTED = R.string.quiz_predict_self_selected;
    static final int UNAVAILABLE = R.string.quiz_predict_unavailable;
    static final int REVEAL_ANNOUNCE = R.string.quiz_predict_reveal_announce;
    static final int COMMIT_ANNOUNCE = R.string.quiz_predict_commit_announce;
    static final int NEXT_CHOOSE = R.string.quiz_predict_next_choose;
    static final int NEXT_MATCHED = R.string.quiz_predict_next_matched;
    static final int NEXT_MATCHED_BLOCKER = R.string.quiz_predict_next_matched_blocker;
    static final int NEXT_PARTLY = R.string.quiz_predict_next_partly;
    static final int NEXT_MISSED = R.string.quiz_predict_next_missed;
}
