/* Trequo player development and welfare - content (Instinct, 2026-11-25).
   Every external claim cites an entry in PD_SOURCES. Items marked "coach judgement"
   are prompts written for this app, not findings from a source. */
const PD_SOURCES = {
  ioc2015: {
    title: "IOC consensus statement on youth athletic development (Bergeron et al., BJSM 2015;49:843)",
    url: "https://bjsm.bmj.com/content/49/13/843",
    note: "Full text read 2026-11-25 from https://bjsm.bmj.com/content/bjsports/49/13/843.full.pdf",
    used: "Overuse injury from disproportionate load with too little rest; psychological overload from demands and expectations set by coaches, parents or the athlete; maturity-related selection around ages 9 to 15; adolescent sleep; relational abuse and organisational threats; supplements are inappropriate for youth performance; the four Cs (competence, confidence, connection, character) as coaching focus.",
  },
  aap2016: {
    title: "AAP Council on Sports Medicine and Fitness, Sports Specialization and Intensive Training in Young Athletes (Pediatrics 2016;138(3):e20162148), via AAP News summary",
    url: "https://publications.aap.org/pediatrics/article/138/3/e20162148/52612/",
    note: "Only the AAP News summary of the report's guidance was read, not the full report: https://publications.aap.org/aapnews/news/13586/Sports-specialization-intensive-training-may-do",
    used: "Fun and lifelong activity as the main aim; several sports until puberty lowers injury, stress and burnout risk; later specialisation; at least three months a year off the main sport in blocks of one month; one or two days off per week; separate the athlete's goals from adults' goals.",
  },
  fifaGuardians: {
    title: "FIFA Guardians child safeguarding programme and toolkit (FIFA, launched 9 July 2019)",
    url: "https://inside.fifa.com/human-rights/fifa-guardians",
    note: "PARTIAL read: about the first 50 KB of the toolkit text via a PDF mirror (principles, steps 1 to 5, part of the closing section; appendices not read), plus the official FIFA programme page and launch release. See content/external-guidance/fifa-guardians-toolkit.md. The toolkit is written for member associations, not individual coaches; your own duties come from your association, club and national law.",
    used: "Associations are expected to have a safeguarding policy, defined roles, a concern-reporting procedure, a code of conduct and training; five principles and five steps; some countries make reporting mandatory.",
  },
  cdcHeadsUp: {
    title: "CDC HEADS UP, fact sheet for youth sports coaches",
    url: "https://www.cdc.gov/heads-up/media/pdfs/youthsports/coaches_engl.pdf",
    note: "Evidence capture in content/external-guidance/cdc-heads-up-coaches.md",
    used: "When in doubt sit them out; only a healthcare provider decides return to play; inform parents.",
  },
};

/* Age bands are the coach's own label for the group. Stage notes are things to consider,
   not universal rules: maturation varies a lot between children of the same age. */
const PD_AGE_BANDS = [
  { id: "u8", label: "Under 8", focus: "Play, many touches, fun, trying several sports.", consider: ["Keep sessions game-like with plenty of ball contact and little waiting.", "Praise effort and bravery over results."], src: ["aap2016"] },
  { id: "u10", label: "Under 10", focus: "Technique through games, varied movement, enjoyment.", consider: ["Rotate positions so nobody is fixed early.", "Avoid heavy selection talk and league-table pressure."], src: ["aap2016", "ioc2015"] },
  { id: "u12", label: "Under 12", focus: "Technique plus simple decisions, mixed sports, rest.", consider: ["Some children mature early or late: do not read a size gap as a talent gap.", "Check that players also have days off and other activities."], src: ["aap2016", "ioc2015"] },
  { id: "u14", label: "Under 14", focus: "Decision-making, growth-aware load, positive environment.", consider: ["Growth spurts can change coordination for a while. Expect and normalise dips.", "Ask players how they feel about training and match load, not only what they did."], src: ["ioc2015", "aap2016"] },
  { id: "u16", label: "Under 16", focus: "Role understanding, recovery habits, own goals.", consider: ["Separate the player's goals from parent and coach goals in the plan.", "Watch for stress from competing demands (school, club, family)."], src: ["ioc2015", "aap2016"] },
  { id: "u18", label: "Under 18 and older", focus: "Specific role, self-management, planned recovery.", consider: ["Planned breaks still matter even when specialised.", "Keep welfare conversations going alongside performance talk."], src: ["aap2016", "ioc2015"] },
];

const PD_FOCUS_AREAS = [
  { id: "technical", label: "Technical", examples: ["First touch under pressure", "Passing weight", "Weaker foot"] },
  { id: "tactical", label: "Tactical", examples: ["Scanning before receiving", "Pressing trigger", "Positioning in own role"] },
  { id: "physical", label: "Physical", examples: ["Movement quality", "Recovery habits"] },
  { id: "psychosocial", label: "Mindset and team", examples: ["Reacting to mistakes", "Communication", "Enjoyment"] },
];

/* Safeguarding self-check: reflection prompts for a coach. This is NOT a compliance test,
   an accreditation, or legal advice. Rules differ by country, federation and club. */
const PD_SAFEGUARDING = [
  { id: "policy", q: "I have read my club or federation's current safeguarding policy and know where to find it.", why: "Requirements differ by country and organisation. Football bodies are expected to have measures in place (FIFA Guardians).", src: ["fifaGuardians"] },
  { id: "contact", q: "I know who the designated safeguarding or welfare contact is and how to reach them.", why: "A concern should go to the named person or service, not be handled alone.", src: ["fifaGuardians"] },
  { id: "report", q: "I know what I must do and who I must tell if a child tells me something worrying or I see concerning behaviour.", why: "Responding when concerns arise is part of the FIFA Guardians approach. Follow your organisation's steps.", src: ["fifaGuardians"] },
  { id: "training", q: "My safeguarding training is current for my organisation, or I have booked it.", why: "This app does not replace required training or checks.", src: ["fifaGuardians"] },
  { id: "twoadults", q: "I know my organisation's rules on lone contact with children, travel, changing rooms and messaging players, and I follow them.", why: "Coach judgement: these rules are set locally, so check yours.", src: [] },
  { id: "head", q: "I know the head-injury steps: remove from play, do not judge severity myself, tell parents, wait for healthcare clearance.", why: "CDC HEADS UP guidance for youth coaches.", src: ["cdcHeadsUp"] },
  { id: "pressure", q: "I have asked at least one player recently how training feels for them, and listened without defending my plan.", why: "Adult-induced pressure and unrealistic expectations are named welfare risks.", src: ["ioc2015"] },
];

const PD_REFLECTION_PROMPTS = [
  "Competence, confidence, connection, character (IOC four Cs): which one did I help this week, and which did I miss?",
  "What did this player enjoy most this week?",
  "What did I see (facts), and what do I think it means (interpretation)?",
  "Which of my instructions might feel like pressure to this player?",
  "What is one small next step the player agreed to?",
  "What would I change in my own coaching for this player?",
];

/* Always-shown questions for the load conversation. No thresholds. */
const PD_LOAD_QUESTIONS = [
  { q: "Do players get one or two days a week away from football?", src: ["aap2016"] },
  { q: "Do they get a few months a year away from the main sport, in blocks of about a month?", src: ["aap2016"] },
  { q: "Do they play for other teams or in other sports, and what is the total?", src: ["ioc2015"] },
  { q: "Are older players sleeping enough around evening sessions and school? (IOC notes many adolescents sleep too little.)", src: ["ioc2015"] },
  { q: "Who set the expectations for this player: the player, a parent or me?", src: ["ioc2015", "aap2016"] },
];

const PD_HELP_BOUNDARIES = [
  "Offering performance supplements to young players is not appropriate (IOC 2015). Leave nutrition and supplement advice to qualified professionals and parents.",
  "Medical or health concerns (pain, injury, illness, eating, mood) are not for the coach to diagnose. Tell the player's parents or guardians and refer to a health professional.",
  "Safeguarding concerns are different. Follow your club or federation's reporting procedure and report to the person it names. Child protection concerns go to specialist services under national rules (FIFA Guardians programme page). Involve parents only where that guidance says it is appropriate, and never tell a person who may be involved in the concern. If a child may be in immediate danger, use your local emergency number (coach judgement).",
  "Do not store health details, diagnoses, photos, birth dates, school info or full names in this app.",
];
