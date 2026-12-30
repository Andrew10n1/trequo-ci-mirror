#!/usr/bin/env python3
"""Deterministic EN/DE lesson-visual-slot extraction (lesson-visual-slots/v1).

Implements ENDE-EXTRACTION-PLAN.md sections 2-3. Verbatim only: every
POPULATED leaf is copied character-for-character from its source field and
stamped with sourceRef + SHA-256 of the text. No machine translation, no
invented copy. A locale with no existing source is marked
MISSING_TRANSLATION per slot (runtime falls back to the primary text with
an honest label; that UI is not this script's job).

Sources (defaults are repo-relative):
  curriculum    android/app/src/main/assets/curriculum.json
                (exporter output; must be the full 570-lesson / 12-track
                library, see tools/export-curriculum.js)
  translations  android/app/src/main/assets/translations/djugend.json
                (only sides that pass the language-ID gate, are not the
                primary locale, and carry translationStatus "curated" are
                merged; the 73 fake-EN sides -- German primary text filed
                under "en" -- are rejected and logged, never dropped
                silently)
  licence       content/lessons.json (backlog prioritisation only)
  batch data    optional --batch-dir with lesson-impl batch JSON files;
                supplies tier/mechanic, specDirection beats (internal
                design directions, render:false, never learner copy) and
                a11y controls, and cross-checks the primary language.
                Without it those fields are null/omitted and the primary
                language comes from language-ID alone.

Primary language is detected by language-ID over the lesson body
(outcome + whyItMatters + teachingPoints + practicalTask +
transferChallenge), never from the title alone: 41 DE-primary lessons
carry an English-looking book title while the body is German.

Outputs: lesson-visuals.json (asset) + coverage report JSON. Both are
deterministic (no timestamps; source files are identified by SHA-256),
so a count diff is the review surface. Exit code is non-zero if any
validation rule or expected count fails; outputs are still written.

Expected counts (plan section 1) are asserted fail-closed: if content
legitimately changes them, update the plan and EXPECTED together.
"""

import argparse
import collections
import hashlib
import json
import re
import sys
from pathlib import Path

SCHEMA = "lesson-visual-slots/v1"
SLOTS = ["title", "objective", "scene", "attention", "commit", "reveal", "transfer"]
EXPECTED = {
    "lessons": 570,
    "tracks": 12,
    "primary_de": 302,
    "primary_en": 268,
    "bilingual": 12,
    "de_lessons": 314,   # 302 primary + 12 curated DE translations
    "en_lessons": 268,   # primary only; 0 true EN translations exist
    "backlog_en_to_de": 256,
    "backlog_de_to_en": 302,
    "rejected_fake_en": 73,
}

DE_STOP = set(
    "der die das den dem des ein eine einen einem einer und oder aber ist sind war "
    "wird werden du dein deine deinem deinen mit für von zu zur zum im am an auf bei "
    "nach vor über unter durch als auch nicht nur so wie was wer wenn dann noch mehr "
    "beim vom ins ans es sich ihr ihre ihrem ihren wir sie er man kann können muss "
    "müssen soll sollen wurde wurden habe haben hat hatte diese dieser diesem diesen "
    "jede jeder jedem alle beiden ersten".split()
)
EN_STOP = set(
    "the a an and or but is are was were be been you your yours with for from to of "
    "in on at by after before over under through as also not only so how what who "
    "when then still more it its their they we he she can could must should will "
    "would have has had this that these those each every all both first".split()
)


def language_id(text):
    """Stopword + umlaut heuristic. Returns (lang, de_score, en_score)."""
    toks = re.findall(r"[a-zäöüß]+", (text or "").lower())
    de = sum(t in DE_STOP for t in toks) + 2 * sum(any(c in t for c in "äöüß") for t in toks)
    en = sum(t in EN_STOP for t in toks)
    lang = "de" if de > en else "en" if en > de else "tie"
    return lang, de, en


def body_text(lesson):
    why = lesson.get("whyItMatters") or {}
    parts = [lesson.get("outcome", ""), why.get("text", "") if isinstance(why, dict) else str(why)]
    parts += lesson.get("teachingPoints") or []
    parts += [lesson.get("practicalTask", ""), lesson.get("transferChallenge", "")]
    return " ".join(p for p in parts if p)


def sha256_text(text):
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def leaf(text, source_ref, provenance):
    return {
        "text": text,
        "sourceRef": source_ref,
        "status": "POPULATED",
        "sha256": sha256_text(text),
        "provenance": provenance,
    }


def missing_leaf(fallback_locale):
    return {
        "text": None,
        "sourceRef": None,
        "status": "MISSING_TRANSLATION",
        "sha256": None,
        "fallbackLocale": fallback_locale,
    }


def slots_from(source, ref_prefix, provenance):
    """Map one lesson body (curriculum lesson or translation side) to slots.

    Field mapping is plan section 2. The quiz `correct` index is never
    copied into a slot; it is referenced lesson-level as commitKeyRef.
    """
    def ref(field):
        return f"{ref_prefix}:{field}"

    quiz0 = (source.get("quiz") or [{}])[0]
    situation = source.get("situationScene") or {}
    why = source.get("whyItMatters") or {}
    why_text = why.get("text", "") if isinstance(why, dict) else str(why)
    return {
        "title": leaf(source["title"], ref("title"), provenance),
        "objective": leaf(source["outcome"], ref("outcome"), provenance),
        "scene": {
            "status": "POPULATED",
            "caption": leaf(situation["cap"], ref("situationScene.cap"), provenance),
            "read": leaf(situation["read"], ref("situationScene.read"), provenance),
        },
        "attention": {
            "status": "POPULATED",
            "points": [leaf(t, ref(f"teachingPoints[{i}]"), provenance)
                       for i, t in enumerate(source.get("teachingPoints") or [])],
            "why": leaf(why_text, ref("whyItMatters.text"), provenance),
        },
        "commit": {
            "status": "POPULATED",
            "prompt": leaf(quiz0["q"], ref("quiz[0].q"), provenance),
            "options": [leaf(t, ref(f"quiz[0].opts[{i}]"), provenance)
                        for i, t in enumerate(quiz0.get("opts") or [])],
        },
        "reveal": {
            "status": "POPULATED",
            "why": leaf(quiz0["why"], ref("quiz[0].why"), provenance),
            "sceneNarration": [leaf(s["cap"], ref(f"scenes[{i}].cap"), provenance)
                               for i, s in enumerate(source.get("scenes") or [])],
            "critique": [
                {"prompt": leaf(pair[0], ref(f"critique[{i}][0]"), provenance),
                 "response": leaf(pair[1], ref(f"critique[{i}][1]"), provenance)}
                for i, pair in enumerate(source.get("critique") or [])
            ],
        },
        "transfer": {
            "status": "POPULATED",
            "challenge": leaf(source["transferChallenge"], ref("transferChallenge"), provenance),
            "practicalTask": leaf(source["practicalTask"], ref("practicalTask"), provenance),
            "apply": [leaf(t, ref(f"apply[{i}]"), provenance)
                      for i, t in enumerate(source.get("apply") or [])],
        },
    }


def missing_slots(fallback_locale):
    m = lambda: missing_leaf(fallback_locale)  # noqa: E731
    return {
        "title": m(),
        "objective": m(),
        "scene": {"status": "MISSING_TRANSLATION", "caption": m(), "read": m()},
        "attention": {"status": "MISSING_TRANSLATION", "points": [], "why": m()},
        "commit": {"status": "MISSING_TRANSLATION", "prompt": m(), "options": []},
        "reveal": {"status": "MISSING_TRANSLATION", "why": m(), "sceneNarration": [], "critique": []},
        "transfer": {"status": "MISSING_TRANSLATION", "challenge": m(), "practicalTask": m(), "apply": []},
    }


def iter_leaves(node):
    if isinstance(node, dict):
        if "status" in node and "text" in node:
            yield node
        else:
            for v in node.values():
                yield from iter_leaves(v)
    elif isinstance(node, list):
        for v in node:
            yield from iter_leaves(v)


FIELD_RE = re.compile(r"^([A-Za-z]+)((?:\[\d+\]|\.[A-Za-z]+)*)$")


def resolve_field(source, field):
    m = FIELD_RE.match(field)
    if not m:
        raise KeyError(field)
    cur = source[m.group(1)]
    for tok in re.findall(r"\[(\d+)\]|\.([A-Za-z]+)", m.group(2)):
        cur = cur[int(tok[0])] if tok[0] else cur[tok[1]]
    return cur


def main():
    repo = Path(__file__).resolve().parent.parent
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--curriculum", default=str(repo / "android/app/src/main/assets/curriculum.json"))
    ap.add_argument("--translations", default=str(repo / "android/app/src/main/assets/translations/djugend.json"))
    ap.add_argument("--licence", default=str(repo / "content/lessons.json"))
    ap.add_argument("--batch-dir", default=None, help="lesson-impl data dir (tier/mechanic/specDirection/a11y)")
    ap.add_argument("--out", default=str(repo / "android/app/src/main/assets/translations/lesson-visuals.json"))
    ap.add_argument("--coverage", default=str(repo / "reports/lesson-visuals-coverage.json"))
    args = ap.parse_args()

    curriculum_bytes = Path(args.curriculum).read_bytes()
    translations_bytes = Path(args.translations).read_bytes()
    curriculum = json.loads(curriculum_bytes)
    translations = json.loads(translations_bytes).get("lessons", {})
    licence_ids = []
    if Path(args.licence).exists():
        licence_ids = [l["id"] for l in json.loads(Path(args.licence).read_text())["lessons"]]
    licence_set = set(licence_ids)

    batch = {}
    if args.batch_dir:
        for f in sorted(Path(args.batch_dir).glob("*.json")):
            for lesson in json.loads(f.read_text()).get("lessons", []):
                batch[lesson["id"]] = lesson

    track_of, order = {}, []
    for track in curriculum["tracks"]:
        for entry in track.get("lessons", []):
            track_of[entry["id"]] = track["id"]
            order.append(entry["id"])

    failures, warnings = [], []
    rejected_sides, skipped_non_library = [], []
    lessons_out, bilingual = [], []
    primary_of = {}

    for lesson_id in order:
        source = curriculum["lessons"][lesson_id]
        primary, de_score, en_score = language_id(body_text(source))
        if primary == "tie":
            failures.append(f"{lesson_id}: primary language-ID tie (de={de_score} en={en_score})")
            primary = "de"
        primary_of[lesson_id] = primary
        other = "en" if primary == "de" else "de"

        batch_lesson = batch.get(lesson_id)
        if batch_lesson:
            objective = batch_lesson.get("objective", {})
            batch_primary = next((loc for loc in ("de", "en")
                                  if objective.get(loc, {}).get("status") == "POPULATED"), None)
            if batch_primary and batch_primary != primary:
                failures.append(f"{lesson_id}: language-ID primary {primary} != batch objective locale {batch_primary}")

        slots = {primary: slots_from(source, f"curriculum.json:{lesson_id}", "source"),
                 other: missing_slots(primary)}

        entry = translations.get(lesson_id)
        if entry:
            for loc in ("de", "en"):
                side = entry.get(loc)
                if not side:
                    continue
                detected, d, e = language_id(body_text(side))
                status = (entry.get("translationStatus") or {}).get(loc)
                record = {"id": lesson_id, "side": loc, "detected": detected,
                          "deScore": d, "enScore": e, "translationStatus": status}
                if detected != loc:
                    # The trap: German primary text filed under "en".
                    record["reason"] = f"language-ID gate: side claimed {loc}, body detected {detected}"
                    rejected_sides.append(record)
                elif loc == primary:
                    record["reason"] = "primary-locale duplicate; primary extracted from curriculum.json"
                    if side.get("title") != source.get("title"):
                        record["titleVariant"] = side.get("title")
                    rejected_sides.append(record)
                elif status != "curated":
                    record["reason"] = f"translationStatus is {status!r}, not 'curated'; not merged"
                    rejected_sides.append(record)
                else:
                    slots[loc] = slots_from(side, f"translations/djugend.json:{lesson_id}:{loc}", "curated")
                    bilingual.append(lesson_id)
                    # Leaf-level language warnings (e.g. one untranslated
                    # teaching point inside an otherwise German side).
                    for lf in iter_leaves(slots[loc]):
                        det, dd, ee = language_id(lf["text"])
                        if det != loc and abs(dd - ee) >= 3:
                            warnings.append(f"{lesson_id} {loc} leaf {lf['sourceRef']} detected {det} "
                                            f"(de={dd} en={ee}): {lf['text'][:80]!r}")

        record = {
            "id": lesson_id,
            "track": track_of[lesson_id],
            "tier": batch_lesson.get("tier") if batch_lesson else None,
            "mechanic": batch_lesson.get("mechanic") if batch_lesson else None,
            "primary": primary,
            "licencePath": lesson_id in licence_set,
            "commitKeyRef": f"curriculum.json:{lesson_id}:quiz[0].correct",
            "slots": {"en": slots["en"], "de": slots["de"]},
        }
        if batch_lesson:
            beats = {}
            for beat in batch_lesson.get("beats", []):
                en_beat = beat.get("en", {})
                if en_beat.get("status") == "POPULATED" and en_beat.get("text"):
                    beats[beat["kind"]] = leaf(en_beat["text"], en_beat["sourceRef"], "spec")
                else:
                    beats[beat["kind"]] = {"text": None, "sourceRef": en_beat.get("sourceRef"),
                                           "status": "PENDING_EXTRACTION", "sha256": None}
            record["specDirection"] = {"render": False, "beats": beats}
            controls = (batch_lesson.get("accessibility", {}).get("talkBack", {}) or {}).get("controls", {})
            record["a11y"] = {
                loc: {"controls": [leaf(t, f"lesson-impl-data:{lesson_id}:accessibility.talkBack.controls.{loc}[{i}]", "source")
                                   for i, t in enumerate(controls.get(loc, []))]}
                for loc in ("en", "de")
            }
        lessons_out.append(record)

    for tid in sorted(translations):
        if tid not in curriculum["lessons"]:
            skipped_non_library.append({"id": tid, "reason": "not in the 570-lesson library (D-Jugend tab lesson)"})

    # ---- validation -------------------------------------------------------
    def slot_status(slots, loc, slot):
        return slots[loc][slot]["status"]

    counts = {
        "lessons": len(lessons_out),
        "tracks": len(curriculum["tracks"]),
        "primary_de": sum(p == "de" for p in primary_of.values()),
        "primary_en": sum(p == "en" for p in primary_of.values()),
        "bilingual": len(bilingual),
        "de_lessons": sum(slot_status(l["slots"], "de", "title") == "POPULATED" for l in lessons_out),
        "en_lessons": sum(slot_status(l["slots"], "en", "title") == "POPULATED" for l in lessons_out),
        "backlog_en_to_de": sum(primary_of[l["id"]] == "en" and l["id"] not in bilingual for l in lessons_out),
        "backlog_de_to_en": sum(primary_of[l["id"]] == "de" and l["id"] not in bilingual for l in lessons_out),
        "rejected_fake_en": sum(1 for r in rejected_sides
                                if r["side"] == "en" and r["detected"] == "de"),
    }
    for key, expected in EXPECTED.items():
        if counts[key] != expected:
            failures.append(f"count {key}: got {counts[key]}, plan expects {expected}")

    # Slot completeness: 7 slots x 570 = 3990 per locale, all-or-nothing.
    slot_counts = {}
    for loc in ("en", "de"):
        slot_counts[loc] = {
            slot: dict(collections.Counter(slot_status(l["slots"], loc, slot) for l in lessons_out))
            for slot in SLOTS
        }
        total = sum(sum(c.values()) for c in slot_counts[loc].values())
        if total != 7 * len(lessons_out):
            failures.append(f"{loc} slot total {total} != {7 * len(lessons_out)}")
    for l in lessons_out:
        for loc in ("en", "de"):
            statuses = {slot_status(l["slots"], loc, s) for s in SLOTS}
            if len(statuses) != 1:
                failures.append(f"{l['id']} {loc}: mixed slot statuses {statuses}")

    # Verbatim: every POPULATED leaf hash-matches and re-resolves to source.
    leaf_counts = collections.Counter()
    for l in lessons_out:
        for loc in ("en", "de"):
            for lf in iter_leaves(l["slots"][loc]):
                leaf_counts[(loc, lf["status"])] += 1
                if lf["status"] != "POPULATED":
                    continue
                if not lf["text"] or not lf["text"].strip():
                    failures.append(f"{l['id']} {loc}: empty POPULATED leaf {lf['sourceRef']}")
                if lf["sha256"] != sha256_text(lf["text"]):
                    failures.append(f"{l['id']} {loc}: sha256 mismatch {lf['sourceRef']}")
                ref = lf["sourceRef"]
                try:
                    if ref.startswith("curriculum.json:"):
                        _, lid, field = ref.split(":", 2)
                        expected_text = resolve_field(curriculum["lessons"][lid], field)
                    elif ref.startswith("translations/djugend.json:"):
                        _, lid, loc2, field = ref.split(":", 3)
                        expected_text = resolve_field(translations[lid][loc2], field)
                    else:
                        continue
                except (KeyError, IndexError, TypeError) as exc:
                    failures.append(f"{l['id']} {loc}: unresolvable sourceRef {ref} ({exc})")
                    continue
                if lf["text"] != expected_text:
                    failures.append(f"{l['id']} {loc}: verbatim drift at {ref}")

    # No answer leakage: no `correct` key anywhere inside slots; commit text
    # must not contain the reveal why (warning: short whys can coincide).
    def has_correct_key(node):
        if isinstance(node, dict):
            return "correct" in node or any(has_correct_key(v) for v in node.values())
        if isinstance(node, list):
            return any(has_correct_key(v) for v in node)
        return False

    for l in lessons_out:
        if has_correct_key(l["slots"]):
            failures.append(f"{l['id']}: 'correct' key inside slots")
        for loc in ("en", "de"):
            commit = l["slots"][loc]["commit"]
            reveal_why = l["slots"][loc]["reveal"]["why"]["text"]
            if commit["status"] == "POPULATED" and reveal_why:
                commit_text = commit["prompt"]["text"] + " " + " ".join(o["text"] for o in commit["options"])
                if reveal_why in commit_text:
                    warnings.append(f"{l['id']} {loc}: commit contains reveal.why verbatim")

    # Option parity on bilingual lessons (count, order source, correct index).
    for lid in bilingual:
        en_q = curriculum["lessons"][lid]["quiz"][0]
        de_q = translations[lid]["de"]["quiz"][0]
        if len(en_q["opts"]) != len(de_q["opts"]) or en_q["correct"] != de_q["correct"]:
            failures.append(f"{lid}: quiz[0] option parity broken "
                            f"(en {len(en_q['opts'])} opts correct={en_q['correct']}, "
                            f"de {len(de_q['opts'])} opts correct={de_q['correct']})")
        en_longest = max(range(len(en_q["opts"])), key=lambda i: len(en_q["opts"][i]))
        de_longest = max(range(len(de_q["opts"])), key=lambda i: len(de_q["opts"][i]))
        if (en_longest == en_q["correct"]) != (de_longest == de_q["correct"]):
            warnings.append(f"{lid}: correct option is longest in one locale only (length bias)")

    backlog_en_de = [l["id"] for l in lessons_out
                     if primary_of[l["id"]] == "en" and l["id"] not in bilingual]
    backlog_de_en = [l["id"] for l in lessons_out
                     if primary_of[l["id"]] == "de" and l["id"] not in bilingual]
    per_track = {}
    for track in curriculum["tracks"]:
        ids = [e["id"] for e in track.get("lessons", [])]
        per_track[track["id"]] = {
            "lessons": len(ids),
            "primaryDe": sum(primary_of[i] == "de" for i in ids),
            "primaryEn": sum(primary_of[i] == "en" for i in ids),
            "deAvailable": sum(slot_status(next(l for l in lessons_out if l["id"] == i)["slots"], "de", "title") == "POPULATED" for i in ids),
            "enAvailable": sum(slot_status(next(l for l in lessons_out if l["id"] == i)["slots"], "en", "title") == "POPULATED" for i in ids),
        }

    coverage = {
        "schema": "lesson-visual-slots/coverage-v1",
        "sources": {
            "curriculumSha256": hashlib.sha256(curriculum_bytes).hexdigest(),
            "translationsSha256": hashlib.sha256(translations_bytes).hexdigest(),
            "batchDir": args.batch_dir,
        },
        "counts": counts,
        "expected": EXPECTED,
        "slotCounts": slot_counts,
        "leafCounts": {f"{loc}:{status}": n for (loc, status), n in sorted(leaf_counts.items())},
        "perTrack": per_track,
        "bilingual": bilingual,
        "rejectedSides": rejected_sides,
        "skippedNonLibrary": skipped_non_library,
        "backlog": {
            "enToDe": backlog_en_de,
            "deToEn": backlog_de_en,
            "licenceFirstDeToEn": [i for i in licence_ids if i in set(backlog_de_en)],
            "licenceInEnToDe": [i for i in licence_ids if i in set(backlog_en_de)],
        },
        "validation": {"failures": failures, "warnings": warnings},
    }

    out_doc = {
        "schema": SCHEMA,
        "rule": "verbatim only; MISSING_TRANSLATION = no existing source, never invented/MT; "
                "specDirection is internal design direction (render:false), never learner copy",
        "sources": coverage["sources"],
        "counts": counts,
        "lessons": lessons_out,
    }
    Path(args.out).parent.mkdir(parents=True, exist_ok=True)
    Path(args.out).write_text(json.dumps(out_doc, ensure_ascii=False, indent=1) + "\n")
    Path(args.coverage).parent.mkdir(parents=True, exist_ok=True)
    Path(args.coverage).write_text(json.dumps(coverage, ensure_ascii=False, indent=1) + "\n")

    print(f"lessons={counts['lessons']} tracks={counts['tracks']} "
          f"primary de={counts['primary_de']} en={counts['primary_en']} "
          f"bilingual={counts['bilingual']} deLessons={counts['de_lessons']} enLessons={counts['en_lessons']} "
          f"backlog en->de={counts['backlog_en_to_de']} de->en={counts['backlog_de_to_en']} "
          f"rejectedFakeEn={counts['rejected_fake_en']}")
    print(f"wrote {args.out}")
    print(f"wrote {args.coverage}")
    for w in warnings:
        print(f"warning: {w}")
    if failures:
        for f in failures:
            print(f"FAIL: {f}", file=sys.stderr)
        return 1
    print("validation: PASS (0 failures, %d warnings)" % len(warnings))
    return 0


if __name__ == "__main__":
    sys.exit(main())
