package com.pitchcraft.coach;

/* Welfare and safeguarding guidance for coaches (audit item 7, 10 Dec 2026).
   Pure content, no Android types, so it is unit-testable on a plain JVM.
   Every section states what a federation actually says and names its source;
   nothing here is invented, and nothing here certifies anyone. Rules differ by
   country, federation and club, so the guidance always points back to the
   coach's own club or federation policy and to keeping training current.
   Sources were read on 10 Dec 2026; see SOURCES. */
final class SafeguardingGuidance {
    private SafeguardingGuidance() {}

    static final class Section {
        final String title;
        final String body;
        final String source;

        Section(String title, String body, String source) {
            this.title = title;
            this.body = body;
            this.source = source;
        }
    }

    static final String NOT_COMPLIANCE = "Not a compliance tool, a certificate, training or legal advice. "
            + "This does not replace your club or federation's safeguarding policy, required training "
            + "or checks, or advice from qualified professionals. Rules differ by country, federation "
            + "and club: read your own policy and keep your training current.";

    static final Section[] SECTIONS = {
        new Section("What safeguarding means here",
                "Football should be a safe, positive and enjoyable experience for every child who takes "
                + "part, whatever their age or ability. UEFA and Terre des hommes built a child safeguarding "
                + "policy, a toolkit and e-learning courses around that promise: the toolkit covers policy, "
                + "risk assessment, safer recruitment, codes of conduct and how to report a concern, and the "
                + "courses include a 45-minute course written for coaches on recognising signs of abuse, "
                + "risk situations in football and how to respond. FIFA's Guardians toolkit works the same "
                + "way for member associations, in five principles and five steps: assess, define the policy, "
                + "implement it, communicate and educate, then monitor and improve.",
                "UEFA Child Safeguarding Toolkit (UEFA / Terre des hommes); FIFA Guardians Toolkit"),
        new Section("Recognise: the forms of harm",
                "The DFB names four forms of interpersonal violence in football: neglect, physical violence, "
                + "psychological violence and sexualised violence. The FA's reporting guidance adds bullying "
                + "and cyberbullying: persistent or repeated hostile and intimidating behaviour towards a child. "
                + "Neglect is a child's basic physical needs consistently not being met, or being regularly left "
                + "alone or unsupervised. Emotional abuse is persistent criticism, denigrating a child or putting "
                + "unrealistic expectations on them. Most suspicions do not arrive as a single clear event; they "
                + "grow from observed changes in a child's behaviour, appearance, attitude or relationships. "
                + "If something feels off, it is worth a note and a conversation, not silence.",
                "DFB Kinder- und Jugendschutz; The FA Guidance Note 2.1, How to report safeguarding concerns"),
        new Section("Respond: when a child tells you something",
                "Stay calm. Reassure the child they have done the right thing and are not to blame. Do not "
                + "promise confidentiality or a particular outcome: explain that you must involve others who can "
                + "help. Listen, do not lead the child with questions, and as soon as you can write down what "
                + "they said in their own words, with what happened, when and where, who was involved and who "
                + "else was there. Then report it through the route below. Do not investigate it yourself and "
                + "do not tell a person who may be involved in the concern.",
                "The FA, Section 2: Reporting concerns; The FA Guidance Note 2.1"),
        new Section("Report: who to tell",
                "In England, report to your club Welfare Officer first, unless the concern involves them. "
                + "If the club does not act, or the concern involves club officials, go to your County FA "
                + "Designated Safeguarding Officer. Serious concerns go to The FA Safeguarding Case Management "
                + "Team at Safeguarding@TheFA.com or on 0800 169 1863. If you cannot reach any of them, call the "
                + "NSPCC Helpline on 0808 800 5000. In England, the Crime and Policing Act (in force 30 April "
                + "2026) requires people in key roles working with children, including in sport, to report "
                + "child sexual abuse. In Germany, report through your club or your regional or state "
                + "association's Safe Sport contact, or to the DFB Safe Sport team at SafeSport@dfb.de; "
                + "independent advice is available from the Safe Sport helpline on 0800 11 222 00. If a child "
                + "is at immediate risk, call the police or children's social care (in Germany: Polizei / "
                + "Jugendamt) straight away. Doing nothing is not an option.",
                "The FA, Section 2: Reporting concerns; DFB Kinder- und Jugendschutz"),
        new Section("Prevent: everyday habits",
                "Prevention is routine, not paperwork. UEFA's toolkit expects a written policy, a risk "
                + "assessment, safer recruitment and a code of conduct that people actually follow. The DFB "
                + "expects everyone in youth football to follow its guidelines for dealing with children and "
                + "young people, including an extended police clearance (erweitertes Führungszeugnis) and a "
                + "signed code of conduct. FIFA's toolkit adds safe recruitment and screening, guidance on "
                + "changing rooms and showers, and care with photographs and social media involving children. "
                + "In your own sessions that means: follow your organisation's rules on lone contact with "
                + "children, travel, changing rooms and messaging players; never be alone with a child "
                + "unseen; and ask the players how training feels for them, then listen without defending "
                + "your plan.",
                "UEFA Child Safeguarding Toolkit; DFB Kinder- und Jugendschutz; FIFA Guardians Toolkit"),
        new Section("Head injury: if in doubt, sit them out",
                "The FA's concussion guidance (updated August 2023) is blunt: at every level of football, a "
                + "player suspected of having concussion must be immediately removed from the pitch, in training "
                + "or in a match, and must not return to play on the day. If in doubt, sit them out. Concussion "
                + "is an injury to the brain; it can follow a direct blow to the head or a blow to the body "
                + "that whips the head, and loss of consciousness happens in only a minority of cases. Return "
                + "to play is a graduated programme with healthcare clearance, and return to education or work "
                + "takes priority over return to play. You do not judge severity yourself: remove, tell the "
                + "parents, wait for healthcare clearance.",
                "The FA Concussion Guidelines (August 2023)")
    };

    /** Sources read 10 Dec 2026. URLs are given in full so a reader can check them. */
    static final String[] SOURCES = {
        "UEFA Child Safeguarding Toolkit (UEFA / Terre des hommes) — "
                + "https://www.uefa.com/news-media/news/025c-0f8e78a0b84a-0ef1f6228e95-1000--uefa-launches-child-safeguarding-toolkit/",
        "UEFA Child & Youth Protection resources — https://www.uefa.com/sustainability/multimedia/resources",
        "The FA, Section 2: Reporting concerns — "
                + "http://www.thefa.com/football-rules-governance/safeguarding/section-2-reporting-concerns",
        "The FA, Guidance Note 2.1: How to report safeguarding concerns (2026) — "
                + "http://www.thefa.com/-/media/thefacom-new/files/rules-and-regulations/safeguarding/section-2/05-11-2026/21-how-to-report-safeguarding-concerns.ashx",
        "The FA Concussion Guidelines (August 2023) — "
                + "https://www.thefa.com/-/media/thefacom-new/files/concussion/the-fa-concussion-guidelines-2023.ashx",
        "DFB Kinder- und Jugendschutz / Safe Sport — https://www.dfb.de/kinder-und-jugendschutz",
        "FIFA Guardians Toolkit — https://inside.fifa.com/human-rights/fifa-guardians/guidance"
    };
}
