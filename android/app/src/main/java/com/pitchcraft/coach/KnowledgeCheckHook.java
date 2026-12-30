package com.pitchcraft.coach;

import android.content.Context;
import android.view.View;

/**
 * Optional inline knowledge-check hook for the editorial reader. A provider returns one single-question
 * view to place after a paragraph, or null for no check at that position. The reader never invents
 * check content: with no provider installed (the default), nothing renders.
 */
public interface KnowledgeCheckHook {
    /**
     * @param afterParagraphIndex zero-based paragraph index this check should follow
     * @return a view to render inline, or null for none
     */
    View createCheck(Context context, String lessonId, int afterParagraphIndex, AnswerSink sink);

    /** The provider reports the answer through this sink; the reader stores the answered state. */
    interface AnswerSink {
        boolean isAnswered(String checkId);

        void onAnswered(String checkId, boolean correct);
    }
}
