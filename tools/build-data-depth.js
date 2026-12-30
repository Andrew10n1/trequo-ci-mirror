// Wire-all W2: merge laneC + laneE content into one Analyse data-depth pack.
// Deterministic; fails closed on missing DE overlay, duplicate ids, unlabelled examples.
const fs=require('fs'),path=require('path');
const root=path.join(__dirname,'..','content','data-depth');
const read=n=>JSON.parse(fs.readFileSync(path.join(root,n),'utf8'));
const lc=read('lanec-curriculum.json'),la=read('lanec-assessment.json'),lv=read('lanec-vocabulary.json');
const ec=read('lanee-curriculum.json'),ee=read('lanee-explainers.json'),ex=read('lanee-examples.json'),
      ea=read('lanee-artefacts.json'),ev=read('lanee-vocabulary.json'),ov=read('de-overlay.json');
const routes={'event-data-literacy':'analysislearn','tracking-data-literacy':'trackingclip',
 'recruitment-funnel':'engines','opposition-data-workflow':'guidedmatch','uncertainty-calibration':'benchmark',
 'coding-reproducibility':'analysisguide','visualisation-honesty':'benchmark','video-data-validation':'matchvideo'};
const guided=[];
for(const m of lc.modules){const d=ov.modules[m.id];if(!d)throw new Error('DE overlay missing '+m.id);
 guided.push({id:m.id,kind:'guided',titleEn:m.title,titleDe:d[0],route:routes[m.id],
  bodyEn:m.objectives.join('\n')+'\nCommit: '+m.commitBeforeReveal+'\nPitfalls: '+m.pitfalls.join('; ')+'\nArtefact: '+m.artefactId+'\n'+m.nextStep,
  bodyDe:d[1]+'\nArtefakt: '+m.artefactId,meta:'synthetic examples only · '+m.source});}
for(const m of ec.guidedModules){const t=m.teach;
 if(!t||!t.en||!t.de)throw new Error('teach EN/DE missing '+m.id);
 if(!t.en.includes('EXAMPLE_NOT_MEASUREMENT')||!t.de.includes('EXAMPLE_NOT_MEASUREMENT'))
  throw new Error('teach synthetic check unlabelled '+m.id);
 guided.push({id:m.id,kind:'guided',titleEn:m.title.en,titleDe:m.title.de,
 route:m.nextStepRoute,bodyEn:m.rule.en+'\n'+t.en+'\n'+m.deadEndGuard.en+'\nWorked example: '+m.workedExample+' · Artefact: '+m.gradedArtefact,
 bodyDe:m.rule.de+'\n'+t.de+'\n'+m.deadEndGuard.de+'\nRechenbeispiel: '+m.workedExample+' · Artefakt: '+m.gradedArtefact,
 meta:'commit-before-reveal · teach depth EN/DE · vocabulary: '+m.vocabulary.join(', ')});}
const unguided=ec.unguidedProtocols.map(p=>({id:p.id,kind:'unguided',titleEn:p.title.en,titleDe:p.title.de,
 route:p.nextStepRoute,bodyEn:p.steps.en.join('\n'),bodyDe:p.steps.de.join('\n'),meta:'unguided protocol'}));
const partLabels={means:'Means',doesNotProve:'Does not prove',sampleUncertainty:'Sample / uncertainty',
 nextCheck:'Next check',checkYourself:'Check yourself',provenance:'Provenance'};
const partLabelsDe={means:'Bedeutung',doesNotProve:'Beweist nicht',sampleUncertainty:'Stichprobe / Unsicherheit',
 nextCheck:'Nächste Prüfung',checkYourself:'Selbst prüfen',provenance:'Herkunft'};
const explainers=ee.explainers.map(e=>({id:e.id,kind:'explainer',titleEn:e.title.en,titleDe:e.title.de,
 route:e.nextStepRoute,engine:e.engine,
 bodyEn:Object.keys(partLabels).map(k=>partLabels[k]+': '+e.parts[k].en).join('\n')+'\nRefusal: '+e.refusal.en,
 bodyDe:Object.keys(partLabelsDe).map(k=>partLabelsDe[k]+': '+e.parts[k].de).join('\n')+'\nAblehnung: '+e.refusal.de,
 meta:'six-part explainer · module '+e.analysisModule}));
const examples=ex.examples.map(e=>{if(e.label!=='EXAMPLE_NOT_MEASUREMENT')throw new Error('unlabelled example '+e.id);
 if(!e.formulaDe||!e.unitDe)throw new Error('example DE formula missing '+e.id);
 return{id:e.id,kind:'example',titleEn:e.title.en,titleDe:e.title.de,route:e.nextStepRoute,label:e.label,
  commitEn:e.commitBeforeReveal.en,commitDe:e.commitBeforeReveal.de,
  bodyEn:e.label+'\n'+e.formula+' = '+e.result+' '+e.unit+'\n'+e.steps.en.join('\n')+'\nFalsifier: '+e.falsifier.en,
  bodyDe:e.label+'\n'+e.formulaDe+' = '+String(e.result).replace('.',',')+' '+e.unitDe+'\n'+e.steps.de.join('\n')+'\nWiderlegung: '+e.falsifier.de,
  meta:'toy arithmetic, not a measurement · module '+e.analysisModule};});
const artefacts=[];
for(const a of la.artefacts){const d=ov.artefacts[a.id];if(!d)throw new Error('DE overlay missing '+a.id);
 artefacts.push({id:a.id,kind:'artefact',titleEn:a.title,titleDe:d[0],route:'portfolio',
  bodyEn:a.guidedFlow+'\nRubric: '+a.rubricAxes.join(', ')+'\nDeveloping: '+a.descriptors.Developing+
   '\nProficient: '+a.descriptors.Proficient+'\nMaster: '+a.descriptors.Master+'\n'+a.ceiling,
  bodyDe:d[1]+'\nRaster: Beobachtung, Interpretation, Falsifikation, Prinzip. Selbstbewertet.',
  meta:a.domain+' · self-graded'});}
for(const a of ea.artefacts)artefacts.push({id:a.id,kind:'artefact',titleEn:a.title.en,titleDe:a.title.de,
 route:a.nextStepRoute,bodyEn:a.brief.en+'\nDeveloping: '+a.levels.developing.en+'\nProficient: '+a.levels.proficient.en+
  '\nMaster: '+a.levels.master.en+'\n'+a.ceiling.en,
 bodyDe:a.brief.de+'\nEntwickelnd: '+a.levels.developing.de+'\nKompetent: '+a.levels.proficient.de+
  '\nMeister: '+a.levels.master.de+'\n'+a.ceiling.de,meta:'module '+a.guidedModule+' · self-graded'});
const quiz=la.quiz.map(q=>{const d=ov.quiz[q.id];if(!d)throw new Error('DE overlay missing '+q.id);
 return{id:q.id,kind:'quiz',titleEn:q.stem,titleDe:d[0],optionsEn:q.options,optionsDe:d[1],answer:q.answer,
  whyEn:q.why,whyDe:d[2],route:'datadepth',meta:q.format+' · difficulty '+q.difficulty+' ('+q.difficultyLabel+')'};});
// vocabulary: laneE first (EN+DE definitions), laneC appended, exact-term dedupe (Kalibrierung)
const seen=new Set(),vocabulary=[];
for(const t of ev.terms){seen.add(t.term.toLowerCase());seen.add(t.en.toLowerCase());vocabulary.push({id:'vocab-'+t.en.replace(/[^a-z0-9]+/gi,'-').toLowerCase(),
 kind:'vocabulary',titleEn:t.en,titleDe:t.term,route:'analysislearn',bodyEn:t.definitionEn,bodyDe:t.definitionDe,meta:t.definitionSource});}
for(const t of lv.terms){if(seen.has(t.term.toLowerCase())||seen.has(t.en.toLowerCase()))continue;seen.add(t.term.toLowerCase());seen.add(t.en.toLowerCase());
 vocabulary.push({id:'vocab-'+t.en.replace(/[^a-z0-9]+/gi,'-').toLowerCase(),kind:'vocabulary',
  titleEn:t.en,titleDe:t.term,route:'analysislearn',
  bodyEn:'German definition (checked for personal use): '+t.definition,bodyDe:t.definition,meta:t.coverage});}
const engineCards=ec.engineCards.map(c=>({id:'engine-'+c.engine,kind:'engine',titleEn:c.title.en,titleDe:c.title.de,
 route:'engines',bodyEn:c.envelope.en+'\nFirst explainer: '+c.firstExplainer,bodyDe:c.envelope.de+'\nErster Erklärtext: '+c.firstExplainer,
 meta:'uncertainty / provenance / next-check envelope'}));
const pack0={guided,unguided,explainers,examples,artefacts,quiz,vocabulary,engineCards};
// Checklist 2026-12-24: data-hub v2 rows + specialist quiz + full DE bodies.
const v2=read('checklist-v2.json'), deFull=read('de-overlay-full.json'),
      lanecDe=read('lanec-de-bodies.json'), specQuiz=read('specialist-quiz.json');
for(const k of['guided','unguided','explainers','examples','artefacts','quiz','vocabulary'])
  for(const row of v2[k]) pack0[k].push(row);
for(const c of v2.engineChecklists) pack0.engineCards.push({id:c.id,kind:'engine',
  titleEn:'Read checklist: '+c.engine,titleDe:'Lese-Checkliste: '+c.engine,route:c.route,
  bodyEn:'Inputs: '+c.inputsEn+'\nRefuse: '+c.refuseEn+'\nNext check: '+c.nextCheckEn+'\nFirst explainer: '+c.firstExplainer,
  bodyDe:'Eingaben: '+c.inputsDe+'\nAblehnung: '+c.refuseDe+'\nNächste Prüfung: '+c.nextCheckDe+'\nErster Erklärtext: '+c.firstExplainer,
  meta:'engine read-checklist · inputs/refusal/next-check'});
// Data-hub v3 (next-parallel 2026-12-24): guided/unguided/explainers/examples/
// artefacts/quiz/vocabulary + engine challenge checklists, same row schema.
const v3=read('checklist-v3.json');
for(const k of['guided','unguided','explainers','examples','artefacts','quiz','vocabulary'])
  for(const row of v3[k]) pack0[k].push(row);
for(const c of v3.engineChecklists) pack0.engineCards.push({id:c.id,kind:'engine',
  titleEn:'Challenge checklist: '+c.engine,titleDe:'Challenge-Checkliste: '+c.engine,route:c.route,
  bodyEn:'Inputs: '+c.inputsEn+'\nRefuse: '+c.refuseEn+'\nNext check: '+c.nextCheckEn+'\nFirst explainer: '+c.firstExplainer,
  bodyDe:'Eingaben: '+c.inputsDe+'\nAblehnung: '+c.refuseDe+'\nNächste Prüfung: '+c.nextCheckDe+'\nErster Erklärtext: '+c.firstExplainer,
  meta:'engine challenge checklist · second read, refusal-first'});
for(const q of specQuiz.items) pack0.quiz.push({id:q.id,kind:'quiz',titleEn:q.titleEn,titleDe:q.titleDe,
  optionsEn:q.optionsEn,optionsDe:q.optionsDe,answer:q.answer,whyEn:q.whyEn,whyDe:q.whyDe,
  route:'licencepath',meta:'specialist '+q.track+' · difficulty '+q.difficulty+' (derived, not response-calibrated)'});
for(const k of['guided','artefacts']) for(const row of pack0[k]){
  if(deFull.bodyDeById[row.id]) row.bodyDe=deFull.bodyDeById[row.id];
  if(lanecDe.modules[row.id]) row.bodyDe=lanecDe.modules[row.id].bodyDe;
}
// LaneC guided teach depth: appended after the DE-body override above so
// neither language loses it; fails closed like the laneE teach gate.
for(const m of lc.modules){const t=m.teach;
 if(!t||!t.en||!t.de)throw new Error('teach EN/DE missing '+m.id);
 if(!t.en.includes('EXAMPLE_NOT_MEASUREMENT')||!t.de.includes('EXAMPLE_NOT_MEASUREMENT'))
  throw new Error('teach synthetic check unlabelled '+m.id);
 const row=pack0.guided.find(i=>i.id===m.id);
 if(!row)throw new Error('guided row missing '+m.id);
 row.bodyEn+='\n'+t.en;row.bodyDe+='\n'+t.de;
 row.meta+=' · teach depth EN/DE';}
// Checklist v2/v3 teach depth: the 8 guided + 4 unguided checklist rows
// were the thinnest remaining bodies (guided 96-136w, unguided 58-93w EN)
// after the laneC slice. Same fail-closed gate; teach is source-only and
// stripped from the shipped row after appending.
for(const src of[v2,v3]) for(const k of['guided','unguided']) for(const m of src[k]){const t=m.teach;
 if(!t||!t.en||!t.de)throw new Error('teach EN/DE missing '+m.id);
 if(!t.en.includes('EXAMPLE_NOT_MEASUREMENT')||!t.de.includes('EXAMPLE_NOT_MEASUREMENT'))
  throw new Error('teach synthetic check unlabelled '+m.id);
 const row=pack0[k].find(i=>i.id===m.id);
 if(!row)throw new Error(k+' row missing '+m.id);
 row.bodyEn+='\n'+t.en;row.bodyDe+='\n'+t.de;
 row.meta+=' · teach depth EN/DE';
 delete row.teach;}
// Guided next-step depth (content/data lane 2026-12-26): the 14 laneC/laneE
// guided rows carried Pitfall/Falle + synthetic label but no explicit
// Next step/Nächster Schritt line (the 8 checklist rows already had one),
// so their route on was implicit. Teach sources now end with an
// individualised next step; this closing invariant refuses any guided
// row left without trap, label or next step in either language.
for(const row of pack0.guided){
 if(!row.bodyEn.includes('Pitfall:')||!row.bodyDe.includes('Falle:')
     ||!row.bodyEn.includes('EXAMPLE_NOT_MEASUREMENT')
     ||!row.bodyDe.includes('EXAMPLE_NOT_MEASUREMENT')
     ||!row.bodyEn.includes('Next step:')
     ||!row.bodyDe.includes('Nächster Schritt:'))
  throw new Error('guided row without trap/label/next-step '+row.id);}
// Guided envelope header (content/data lane D 2026-12-26): guided was
// the last pack section with no Inputs/Refuse/Next check declaration
// (0/22) after engines reached 15/15 and the unguided header was
// authored, yet guided modules are where inputs and refusal must be
// declared before the objectives. Individualised header fields in
// content/data-depth/guided-envelope.json (disjoint from the unguided
// envelope source) are inserted at the top of each body; the block
// fails closed on missing/extra id or field, and the closing
// invariant refuses any row whose header is missing or out of order
// before Pitfall/Falle in either language. Note: the 8 checklist
// rows carry Next step in their objectives before the teach Pitfall,
// so the invariant pins header-to-Pitfall ordering, not Next-step
// position (same shape as the unguided v3 pair).
{const ge=read('guided-envelope.json').envelope;
 const seen=new Set();
 for(const row of pack0.guided){const t=ge[row.id];
  if(!t)throw new Error('guided envelope header missing '+row.id);
  for(const k of['inputsEn','refuseEn','nextCheckEn','inputsDe','refuseDe','nextCheckDe'])
   if(!t[k])throw new Error('guided envelope header field missing '+row.id+' '+k);
  seen.add(row.id);
  row.bodyEn='Inputs: '+t.inputsEn+'\nRefuse: '+t.refuseEn
   +'\nNext check: '+t.nextCheckEn+'\n'+row.bodyEn;
  row.bodyDe='Eingaben: '+t.inputsDe+'\nAblehnung: '+t.refuseDe
   +'\nNächste Prüfung: '+t.nextCheckDe+'\n'+row.bodyDe;
  row.meta+=' · envelope header EN/DE';}
 for(const id of Object.keys(ge))
  if(!seen.has(id))throw new Error('guided envelope id has no guided row '+id);
 const ordered=(body,labels)=>labels.every((l,i)=>
  body.indexOf(l)>=0&&(i===0||body.indexOf(labels[i-1])<body.indexOf(l)));
 for(const row of pack0.guided)
  if(!row.meta.includes('envelope header EN/DE')
      ||!row.bodyEn.startsWith('Inputs: ')
      ||!row.bodyDe.startsWith('Eingaben: ')
      ||!ordered(row.bodyEn,['Inputs:','Refuse:','Next check:','Pitfall:'])
      ||!ordered(row.bodyDe,['Eingaben:','Ablehnung:','Nächste Prüfung:','Falle:']))
   throw new Error('guided row without envelope header '+row.id);}
// Answer-position balance (quiz second-read lane 2026-12-27): authored
// rows put the correct option at one index almost everywhere and the
// screen renders file order. The old double rotation (by index, then
// by id hash) still left runs of nine identical answer slots, so a
// learner could ride position instead of content. Place answers
// deterministically from the id hash, but refuse a third identical
// slot in a row and any slot taking over two fifths of the quiz;
// EN+DE rotate together, answer remapped, content unchanged.
{const placed=[];const counts={};
 for(const q of pack0.quiz){
  if(!Array.isArray(q.optionsEn)||q.optionsEn.length<2
      ||q.optionsEn.length!==q.optionsDe.length
      ||!(q.answer>=0&&q.answer<q.optionsEn.length))
    throw new Error('quiz options/answer invalid '+q.id);
  const n=q.optionsEn.length;
  let h=0;for(let i=0;i<q.id.length;i++)h+=(i+1)*q.id.charCodeAt(i);
  let target=h%n;
  for(let k=0;k<n;k++){const cand=(h+k)%n;
   const run=placed.length>=2&&placed[placed.length-1]===cand
     &&placed[placed.length-2]===cand;
   if(!run&&(counts[cand]||0)<Math.ceil(0.4*pack0.quiz.length)){
     target=cand;break;}}
  const shift=(target-q.answer+n)%n;
  const rot=a=>a.map((_,i)=>a[(i-shift+a.length)%a.length]);
  q.optionsEn=rot(q.optionsEn);q.optionsDe=rot(q.optionsDe);
  q.answer=target;placed.push(target);counts[target]=(counts[target]||0)+1;}
 for(const [pos,n] of Object.entries(counts))
   if(n>0.4*pack0.quiz.length||n<0.2*pack0.quiz.length)
     throw new Error('quiz answer position '+pos+' skewed: '+n+'/'+pack0.quiz.length);
 for(let i=2;i<placed.length;i++)
   if(placed[i]===placed[i-1]&&placed[i]===placed[i-2])
     throw new Error('quiz answer slot run at '+i);}
// Artefact teach depth (content/data lane C 2026-12-25): worked graded
// excerpt + synthetic check + does-not-prove + next step appended to every
// artefact body after all rows (laneC/laneE/checklist) are assembled and
// DE overrides applied; fails closed like the guided teach gates — every
// artefact row must have teach EN/DE with the synthetic label, and the
// teach file must not carry ids with no artefact row.
// Artefact trap depth (content/data lane 2026-12-26): the 19 artefact
// rows were the next trap-less bodies (188-216w EN, Trap/Falle 0/19)
// after the engine slice, unlike explainers/examples/engines (full).
// Individualised Trap/Falle + guard now sits inside each teach body
// before its next step; the gate and closing invariant refuse any
// artefact row left without trap, label or next step in either language.
{const at=read('artefact-teach.json').teach;
 const seen=new Set();
 for(const row of pack0.artefacts){const t=at[row.id];
  if(!t||!t.en||!t.de)throw new Error('artefact teach EN/DE missing '+row.id);
  if(!t.en.includes('EXAMPLE_NOT_MEASUREMENT')||!t.de.includes('EXAMPLE_NOT_MEASUREMENT'))
   throw new Error('artefact teach synthetic check unlabelled '+row.id);
  if(!t.en.includes('Trap:')||!t.de.includes('Falle:')
      ||!t.en.includes('Next step:')||!t.de.includes('Nächster Schritt:'))
   throw new Error('artefact teach trap/next-step missing '+row.id);
  seen.add(row.id);
  row.bodyEn+='\n'+t.en;row.bodyDe+='\n'+t.de;
  row.meta+=' · teach depth EN/DE · trap depth EN/DE';}
 for(const id of Object.keys(at))
  if(!seen.has(id))throw new Error('artefact teach id has no artefact row '+id);
 for(const row of pack0.artefacts)
  if(!row.meta.includes('trap depth EN/DE')
      ||!row.bodyEn.includes('Trap:')||!row.bodyDe.includes('Falle:')
      ||!row.bodyEn.includes('EXAMPLE_NOT_MEASUREMENT')
      ||!row.bodyDe.includes('EXAMPLE_NOT_MEASUREMENT')
      ||!row.bodyEn.includes('Next step:')
      ||!row.bodyDe.includes('Nächster Schritt:'))
   throw new Error('artefact row without trap depth '+row.id);}
// Artefact envelope header (content/data lane D 2026-12-26): after
// guided 22/22, unguided 7/7 and engine cards 15/15, the 19 graded
// artefacts were the smallest complete pack section with no
// Inputs/Refuse/Next check declaration (0/19 EN+DE; examples 0/26 and
// vocabulary 0/62 remain), yet a self-graded artefact is where inputs
// and refusal must be declared before the brief and rubric are read.
// Individualised header fields in artefact-envelope.json are inserted
// at the top of each body; the block fails closed on missing/extra id
// or field, and the closing invariant refuses any row whose header is
// missing or out of order before Trap/Falle in either language.
{const ae=read('artefact-envelope.json').envelope;
 const seen=new Set();
 for(const row of pack0.artefacts){const t=ae[row.id];
  if(!t)throw new Error('artefact envelope header missing '+row.id);
  for(const k of['inputsEn','refuseEn','nextCheckEn','inputsDe','refuseDe','nextCheckDe'])
   if(!t[k])throw new Error('artefact envelope header field missing '+row.id+' '+k);
  seen.add(row.id);
  row.bodyEn='Inputs: '+t.inputsEn+'\nRefuse: '+t.refuseEn
   +'\nNext check: '+t.nextCheckEn+'\n'+row.bodyEn;
  row.bodyDe='Eingaben: '+t.inputsDe+'\nAblehnung: '+t.refuseDe
   +'\nNächste Prüfung: '+t.nextCheckDe+'\n'+row.bodyDe;
  row.meta+=' · envelope header EN/DE';}
 for(const id of Object.keys(ae))
  if(!seen.has(id))throw new Error('artefact envelope id has no artefact row '+id);
 const ordered=(body,labels)=>labels.every((l,i)=>
  body.indexOf(l)>=0&&(i===0||body.indexOf(labels[i-1])<body.indexOf(l)));
 for(const row of pack0.artefacts)
  if(!row.meta.includes('envelope header EN/DE')
      ||!row.bodyEn.startsWith('Inputs: ')
      ||!row.bodyDe.startsWith('Eingaben: ')
      ||!ordered(row.bodyEn,['Inputs:','Refuse:','Next check:','Trap:'])
      ||!ordered(row.bodyDe,['Eingaben:','Ablehnung:','Nächste Prüfung:','Falle:']))
   throw new Error('artefact row without envelope header '+row.id);}
// Artefact rubric depth (content/data lane D 2026-12-26): with every
// pack section enveloped, the graded artefacts still graded against
// templated rubrics -- all 19 rows shared one of only 3 descriptor
// sets (11/4/4; Developing/Proficient/Master each 3 unique texts per
// language), and the largest set named brief-fit and video validation
// even on the causal-claim and coding-reliability artefacts.
// Individualised axes + descriptors EN/DE in artefact-rubric.json
// replace the templated lines; the block fails closed on missing/
// extra id, missing or digit-bearing field, duplicated field text, or
// a descriptor line that does not match exactly once, and the closing
// invariant refuses any row whose rubric is not the sourced text.
{const ar=read('artefact-rubric.json').rubric;
 const fields=['axesEn','developingEn','proficientEn','masterEn',
  'axesDe','developingDe','proficientDe','masterDe'];
 const seen=new Set();
 for(const k of fields){
  const vals=Object.values(ar).map(t=>t[k]);
  if(new Set(vals).size!==vals.length)
   throw new Error('artefact rubric field not individualised '+k);}
 const swap=(body,label,text,id)=>{
  const re=new RegExp('^'+label+': .*$','m');
  const hits=body.match(new RegExp('^'+label+': ','gm'))||[];
  if(hits.length!==1)
   throw new Error('artefact rubric line count '+id+' '+label+' '+hits.length);
  return body.replace(re,label+': '+text);};
 for(const row of pack0.artefacts){const t=ar[row.id];
  if(!t)throw new Error('artefact rubric missing '+row.id);
  for(const k of fields){
   if(!t[k])throw new Error('artefact rubric field missing '+row.id+' '+k);
   if(/\d/.test(t[k]))
    throw new Error('artefact rubric field carries digits '+row.id+' '+k);}
  seen.add(row.id);
  if(/^Rubric: /m.test(row.bodyEn))
   row.bodyEn=swap(row.bodyEn,'Rubric',t.axesEn,row.id);
  else row.bodyEn=row.bodyEn.replace(/^Developing: /m,
   'Rubric: '+t.axesEn+'\nDeveloping: ');
  row.bodyEn=swap(row.bodyEn,'Developing',t.developingEn,row.id);
  row.bodyEn=swap(row.bodyEn,'Proficient',t.proficientEn,row.id);
  row.bodyEn=swap(row.bodyEn,'Master',t.masterEn,row.id);
  if(/^Raster: /m.test(row.bodyDe))
   row.bodyDe=swap(row.bodyDe,'Raster',t.axesDe,row.id);
  else row.bodyDe=row.bodyDe.replace(/^Entwickelnd: /m,
   'Raster: '+t.axesDe+'\nEntwickelnd: ');
  row.bodyDe=swap(row.bodyDe,'Entwickelnd',t.developingDe,row.id);
  row.bodyDe=swap(row.bodyDe,'Kompetent',t.proficientDe,row.id);
  row.bodyDe=swap(row.bodyDe,'Meister',t.masterDe,row.id);
  row.meta+=' · rubric depth EN/DE';}
 for(const id of Object.keys(ar))
  if(!seen.has(id))throw new Error('artefact rubric id has no artefact row '+id);
 for(const row of pack0.artefacts){const t=ar[row.id];
  if(!row.meta.includes('rubric depth EN/DE')
      ||!row.bodyEn.includes('\nRubric: '+t.axesEn+'\nDeveloping: '+t.developingEn
        +'\nProficient: '+t.proficientEn+'\nMaster: '+t.masterEn+'\n')
      ||!row.bodyDe.includes('\nRaster: '+t.axesDe+'\nEntwickelnd: '+t.developingDe
        +'\nKompetent: '+t.proficientDe+'\nMeister: '+t.masterDe+'\n'))
   throw new Error('artefact row without rubric depth '+row.id);}}
// Engine teach depth (content/data lane C 2026-12-25): the 15 engine
// cards were the thinnest pack rows (24-49w EN) and the 5 engine cards
// shared one templated envelope body. Use + synthetic check +
// does-not-prove + next step appended after all rows are assembled;
// fails closed like the artefact teach gate.
// Engine trap depth (content/data lane 2026-12-26): the 15 engine rows
// were then the thinnest trap-less bodies (136-161w EN, Trap/Falle
// 0/15) after the example slice, unlike explainers/examples (full).
// Individualised Trap/Falle + guard now sits inside each teach body
// before its next step; the gate and closing invariant refuse any
// engine row left without trap, label or next step in either language.
// Engine envelope header (content/data lane D 2026-12-26): the 5 core
// engine cards lacked the Inputs/Refuse/Next check header the 10
// checklist/challenge cards carry, despite their meta claiming an
// uncertainty/provenance/next-check envelope. Individualised header
// fields in engine-teach.json are inserted before First explainer so
// all 15 run Inputs -> Refuse -> Next check -> First explainer -> Use
// EN+DE; the closing invariant fails closed on any missing or
// out-of-order header line in either language.
{const et=read('engine-teach.json').teach;
 const seen=new Set();
 for(const row of pack0.engineCards){const t=et[row.id];
  if(!t||!t.en||!t.de)throw new Error('engine teach EN/DE missing '+row.id);
  if(!t.en.includes('EXAMPLE_NOT_MEASUREMENT')||!t.de.includes('EXAMPLE_NOT_MEASUREMENT'))
   throw new Error('engine teach synthetic check unlabelled '+row.id);
  if(!t.en.includes('Trap:')||!t.de.includes('Falle:')
      ||!t.en.includes('Next step:')||!t.de.includes('Nächster Schritt:'))
   throw new Error('engine teach trap/next-step missing '+row.id);
  const core=!row.id.endsWith('-checklist')&&!row.id.endsWith('-challenge');
  if(core){
   for(const k of['inputsEn','refuseEn','nextCheckEn','inputsDe','refuseDe','nextCheckDe'])
    if(!t[k])throw new Error('engine envelope header field missing '+row.id+' '+k);
   if(!row.bodyEn.includes('\nFirst explainer: ')
       ||!row.bodyDe.includes('\nErster Erklärtext: '))
    throw new Error('engine first-explainer anchor missing '+row.id);
   row.bodyEn=row.bodyEn.replace('\nFirst explainer: ',
    '\nInputs: '+t.inputsEn+'\nRefuse: '+t.refuseEn
    +'\nNext check: '+t.nextCheckEn+'\nFirst explainer: ');
   row.bodyDe=row.bodyDe.replace('\nErster Erklärtext: ',
    '\nEingaben: '+t.inputsDe+'\nAblehnung: '+t.refuseDe
    +'\nNächste Prüfung: '+t.nextCheckDe+'\nErster Erklärtext: ');}
  seen.add(row.id);
  row.bodyEn+='\n'+t.en;row.bodyDe+='\n'+t.de;
  row.meta+=' · teach depth EN/DE · trap depth EN/DE · envelope header EN/DE';}
 for(const id of Object.keys(et))
  if(!seen.has(id))throw new Error('engine teach id has no engine row '+id);
 const ordered=(body,labels)=>labels.every((l,i)=>
  body.indexOf(l)>=0&&(i===0||body.indexOf(labels[i-1])<body.indexOf(l)));
 for(const row of pack0.engineCards)
  if(!row.meta.includes('trap depth EN/DE')
      ||!row.meta.includes('envelope header EN/DE')
      ||!ordered(row.bodyEn,['Inputs:','Refuse:','Next check:','First explainer:','Use:'])
      ||!ordered(row.bodyDe,['Eingaben:','Ablehnung:','Nächste Prüfung:','Erster Erklärtext:','Nutzen:'])
      ||!row.bodyEn.includes('Trap:')||!row.bodyDe.includes('Falle:')
      ||!row.bodyEn.includes('EXAMPLE_NOT_MEASUREMENT')
      ||!row.bodyDe.includes('EXAMPLE_NOT_MEASUREMENT')
      ||!row.bodyEn.includes('Next step:')
      ||!row.bodyDe.includes('Nächster Schritt:'))
   throw new Error('engine row without trap/envelope depth '+row.id);}
// Vocabulary teach depth (content/data lane C 2026-12-25): the 62
// vocabulary rows were the thinnest pack rows (8-28w EN / 8-22w DE
// definitions only). Use + synthetic check + does-not-prove + next
// step appended after all rows are assembled; fails closed like the
// artefact/engine teach gates.
// Vocabulary trap depth (content/data lane D 2026-12-26): vocabulary
// was the last pack section with no labelled Trap/Falle (0/62 EN,
// 0/62 DE as a labelled line) while guided/unguided (Pitfall/Falle),
// explainers, examples, artefacts and engines all carry one.
// Individualised trap inserted before Next step/Nächster Schritt so
// the route on stays final; the teach gate and closing invariant
// refuse any vocabulary row without trap, label or next step in
// either language.
{const vt=read('vocabulary-teach.json').teach;
 const seen=new Set();
 for(const row of pack0.vocabulary){const t=vt[row.id];
  if(!t||!t.en||!t.de)throw new Error('vocabulary teach EN/DE missing '+row.id);
  if(!t.en.includes('EXAMPLE_NOT_MEASUREMENT')||!t.de.includes('EXAMPLE_NOT_MEASUREMENT'))
   throw new Error('vocabulary teach synthetic check unlabelled '+row.id);
  if(!t.en.includes('Trap:')||!t.de.includes('Falle:')
      ||!t.en.includes('Next step:')||!t.de.includes('Nächster Schritt:'))
   throw new Error('vocabulary teach trap/next-step missing '+row.id);
  if(!(t.en.indexOf('Trap:')<t.en.indexOf('Next step:'))
      ||!(t.de.indexOf('Falle:')<t.de.indexOf('Nächster Schritt:')))
   throw new Error('vocabulary teach trap not before next step '+row.id);
  seen.add(row.id);
  row.bodyEn+='\n'+t.en;row.bodyDe+='\n'+t.de;
  row.meta+=' · teach depth EN/DE · trap depth EN/DE';}
 for(const id of Object.keys(vt))
  if(!seen.has(id))throw new Error('vocabulary teach id has no vocabulary row '+id);
 for(const row of pack0.vocabulary)
  if(!row.meta.includes('trap depth EN/DE')
      ||!row.bodyEn.includes('Trap:')||!row.bodyDe.includes('Falle:')
      ||!row.bodyEn.includes('EXAMPLE_NOT_MEASUREMENT')
      ||!row.bodyDe.includes('EXAMPLE_NOT_MEASUREMENT')
      ||!row.bodyEn.includes('Next step:')
      ||!row.bodyDe.includes('Nächster Schritt:'))
   throw new Error('vocabulary row without trap depth '+row.id);}
// Vocabulary envelope header (content/data lane D 2026-12-26):
// vocabulary was the last named envelope gap (0/62) after guided,
// unguided, artefacts, explainers and examples, yet a definition is
// where inputs and refusal must be declared before the term is used.
// Individualised header fields in vocabulary-envelope.json are
// inserted at the top of each body; the block fails closed on
// missing/extra id or field, and the closing invariant refuses any
// row whose header is missing or out of order before Trap/Falle in
// either language.
{const ve=read('vocabulary-envelope.json').envelope;
 const seen=new Set();
 for(const row of pack0.vocabulary){const t=ve[row.id];
  if(!t)throw new Error('vocabulary envelope header missing '+row.id);
  for(const k of['inputsEn','refuseEn','nextCheckEn','inputsDe','refuseDe','nextCheckDe'])
   if(!t[k])throw new Error('vocabulary envelope header field missing '+row.id+' '+k);
  seen.add(row.id);
  row.bodyEn='Inputs: '+t.inputsEn+'\nRefuse: '+t.refuseEn
   +'\nNext check: '+t.nextCheckEn+'\n'+row.bodyEn;
  row.bodyDe='Eingaben: '+t.inputsDe+'\nAblehnung: '+t.refuseDe
   +'\nNächste Prüfung: '+t.nextCheckDe+'\n'+row.bodyDe;
  row.meta+=' · envelope header EN/DE';}
 for(const id of Object.keys(ve))
  if(!seen.has(id))throw new Error('vocabulary envelope id has no vocabulary row '+id);
 const ordered=(body,labels)=>labels.every((l,i)=>
  body.indexOf(l)>=0&&(i===0||body.indexOf(labels[i-1])<body.indexOf(l)));
 for(const row of pack0.vocabulary)
  if(!row.meta.includes('envelope header EN/DE')
      ||!row.bodyEn.startsWith('Inputs: ')
      ||!row.bodyDe.startsWith('Eingaben: ')
      ||!ordered(row.bodyEn,['Inputs:','Refuse:','Next check:','Trap:'])
      ||!ordered(row.bodyDe,['Eingaben:','Ablehnung:','Nächste Prüfung:','Falle:']))
   throw new Error('vocabulary row without envelope header '+row.id);}
// Explainer teach depth (content/data lane 2026-12-26): the 30 explainer
// rows were the next thinnest teach rows (142-183w EN / 127-161w DE,
// six-part bodies with no worked synthetic check) after the vocabulary
// slice. Use + synthetic check + does-not-prove + next step appended
// after all rows are assembled; fails closed like the vocabulary gate.
{const xt=read('explainer-teach.json').teach;
 const seen=new Set();
 for(const row of pack0.explainers){const t=xt[row.id];
  if(!t||!t.en||!t.de)throw new Error('explainer teach EN/DE missing '+row.id);
  if(!t.en.includes('EXAMPLE_NOT_MEASUREMENT')||!t.de.includes('EXAMPLE_NOT_MEASUREMENT'))
   throw new Error('explainer teach synthetic check unlabelled '+row.id);
  if(!t.en.includes('Trap:')||!t.de.includes('Falle:')
      ||!t.en.includes('Next step:')||!t.de.includes('Nächster Schritt:'))
   throw new Error('explainer teach trap/next-step missing '+row.id);
  seen.add(row.id);
  row.bodyEn+='\n'+t.en;row.bodyDe+='\n'+t.de;
  row.meta+=' · teach depth EN/DE';}
 for(const id of Object.keys(xt))
  if(!seen.has(id))throw new Error('explainer teach id has no explainer row '+id);}
// Explainer inputs header (content/data lane D 2026-12-26): after
// guided 22/22, unguided 7/7, artefacts 19/19 and engine cards 15/15,
// the 30 explainers already carried Next check and Refusal in their
// six-part bodies but declared no Inputs (0/30 EN+DE; examples 0/26
// and vocabulary 0/62 remain), so a reader met the meaning before
// learning what data the read is allowed to stand on. Individualised
// header fields in explainer-inputs.json are inserted at the top of
// each body; the block fails closed on missing/extra id or field, and
// the closing invariant refuses any row whose header is missing or
// out of order before Means/Bedeutung in either language.
{const xi=read('explainer-inputs.json').envelope;
 const seen=new Set();
 for(const row of pack0.explainers){const t=xi[row.id];
  if(!t)throw new Error('explainer inputs header missing '+row.id);
  for(const k of['inputsEn','inputsDe'])
   if(!t[k])throw new Error('explainer inputs header field missing '+row.id+' '+k);
  seen.add(row.id);
  row.bodyEn='Inputs: '+t.inputsEn+'\n'+row.bodyEn;
  row.bodyDe='Eingaben: '+t.inputsDe+'\n'+row.bodyDe;
  row.meta+=' · inputs header EN/DE';}
 for(const id of Object.keys(xi))
  if(!seen.has(id))throw new Error('explainer inputs id has no explainer row '+id);
 const ordered=(body,labels)=>labels.every((l,i)=>
  body.indexOf(l)>=0&&(i===0||body.indexOf(labels[i-1])<body.indexOf(l)));
 for(const row of pack0.explainers)
  if(!row.meta.includes('inputs header EN/DE')
      ||!row.bodyEn.startsWith('Inputs: ')
      ||!row.bodyDe.startsWith('Eingaben: ')
      ||!ordered(row.bodyEn,['Inputs:','Means:','Does not prove:','Next check:','Refusal:','Trap:'])
      ||!ordered(row.bodyDe,['Eingaben:','Bedeutung:','Beweist nicht:','Nächste Prüfung:','Ablehnung:','Falle:']))
   throw new Error('explainer row without inputs header '+row.id);}
// Unguided teach depth (content/data lane 2026-12-26): the 3 laneE
// unguided protocols were the thinnest unguided rows (126-167w EN,
// steps only, no synthetic label) after the explainer slice; the 4
// checklist unguided rows already carry teach from their sources.
// Do/why/synthetic check/does-not-prove/pitfall/commit appended after
// all rows are assembled; fails closed like the explainer gate, and
// the closing invariant refuses any unguided row left without teach.
// Unguided next-step depth (content/data lane 2026-12-26): only 2/7
// unguided rows carried an explicit Next step/Nächster Schritt line
// (the checklist v3 pair, in their steps); the 3 laneE protocols and
// the checklist v2 pair ended at Commit, so the route on was implicit.
// Their teach bodies now end with an individualised next step naming
// the artefact to file and the route on; the teach gate and the
// closing invariant refuse any unguided row without a next step in
// either language (final-body level, since the v3 pair carry theirs
// in steps, not teach).
{const ut=read('unguided-teach.json').teach;
 const seen=new Set();
 for(const p of ec.unguidedProtocols){const t=ut[p.id];
  if(!t||!t.en||!t.de)throw new Error('unguided teach EN/DE missing '+p.id);
  if(!t.en.includes('EXAMPLE_NOT_MEASUREMENT')||!t.de.includes('EXAMPLE_NOT_MEASUREMENT'))
   throw new Error('unguided teach synthetic check unlabelled '+p.id);
  if(!t.en.includes('Next step:')||!t.de.includes('Nächster Schritt:'))
   throw new Error('unguided teach next-step missing '+p.id);
  const row=pack0.unguided.find(i=>i.id===p.id);
  if(!row)throw new Error('unguided row missing '+p.id);
  seen.add(p.id);
  row.bodyEn+='\n'+t.en;row.bodyDe+='\n'+t.de;
  row.meta+=' · teach depth EN/DE';}
 for(const id of Object.keys(ut))
  if(!seen.has(id))throw new Error('unguided teach id has no laneE protocol '+id);
 for(const row of pack0.unguided){
  if(!row.meta.includes('teach depth EN/DE')
      ||!row.bodyEn.includes('EXAMPLE_NOT_MEASUREMENT')
      ||!row.bodyDe.includes('EXAMPLE_NOT_MEASUREMENT')
      ||!row.bodyEn.includes('Next step:')
      ||!row.bodyDe.includes('Nächster Schritt:'))
   throw new Error('unguided row without teach/next-step depth '+row.id);
  row.meta+=' · next-step depth EN/DE';}}
// Unguided envelope header (content/data lane D 2026-12-26): after the
// engine cards reached Inputs/Refuse/Next check 15/15, the 7 unguided
// protocols were the only pack section with no envelope header (0/7
// EN+DE) — steps and teach named refusals in prose but never declared
// inputs, refusal and next check up front. Individualised header
// fields in unguided-envelope.json are inserted at the top of each
// body so all 7 run Inputs -> Refuse -> Next check -> steps -> Do
// EN+DE; the closing invariant fails closed on any missing
// or out-of-order header line in either language.
{const ue=read('unguided-envelope.json').envelope;
 const seen=new Set();
 for(const row of pack0.unguided){const t=ue[row.id];
  if(!t)throw new Error('unguided envelope missing '+row.id);
  for(const k of['inputsEn','refuseEn','nextCheckEn','inputsDe','refuseDe','nextCheckDe'])
   if(!t[k])throw new Error('unguided envelope field missing '+row.id+' '+k);
  seen.add(row.id);
  row.bodyEn='Inputs: '+t.inputsEn+'\nRefuse: '+t.refuseEn
   +'\nNext check: '+t.nextCheckEn+'\n'+row.bodyEn;
  row.bodyDe='Eingaben: '+t.inputsDe+'\nAblehnung: '+t.refuseDe
   +'\nNächste Prüfung: '+t.nextCheckDe+'\n'+row.bodyDe;
  row.meta+=' · envelope header EN/DE';}
 for(const id of Object.keys(ue))
  if(!seen.has(id))throw new Error('unguided envelope id has no unguided row '+id);
 // Header order only, ending at Do/Tun: the v3 pair carry their
 // Next step as numbered step 5 before Do, the other five end on it.
 const ordered=(body,labels)=>labels.every((l,i)=>
  body.indexOf(l)>=0&&(i===0||body.indexOf(labels[i-1])<body.indexOf(l)));
 for(const row of pack0.unguided)
  if(!row.meta.includes('envelope header EN/DE')
      ||!ordered(row.bodyEn,['Inputs:','Refuse:','Next check:','Do:'])
      ||!ordered(row.bodyDe,['Eingaben:','Ablehnung:','Nächste Prüfung:','Tun:']))
   throw new Error('unguided row without envelope header '+row.id);}
// Quiz teach depth (content/data lane 2026-12-26): the 40 data-depth
// quiz rows (route datadepth) carried the thinnest reveal text in the
// pack (whyEn 3-11w, whyDe 2-11w) while the 42 specialist licencepath
// rows already carry 16-30w explanations. Trap + synthetic check +
// next step appended to whyEn/whyDe after all rows are assembled and
// options rotated; fails closed like the unguided gate, and the
// closing invariant refuses any datadepth quiz row left without teach.
// Quiz does-not-prove depth (content/data lane D 2026-12-26): quiz was
// the last pack section with no labelled Does not prove/Beweist nicht
// (0/82) while guided/unguided/explainers/examples/artefacts/
// vocabulary/engines carry 181/181. Individualised does-not-prove now
// sits between the synthetic check and Next step in both quiz teach
// files; gates below refuse any quiz row without it in either language.
{const qt=read('quiz-teach.json').teach;
 const seen=new Set();
 for(const row of pack0.quiz){if(row.route!=='datadepth')continue;
  const t=qt[row.id];
  if(!t||!t.en||!t.de)throw new Error('quiz teach EN/DE missing '+row.id);
  if(!t.en.includes('EXAMPLE_NOT_MEASUREMENT')||!t.de.includes('EXAMPLE_NOT_MEASUREMENT'))
   throw new Error('quiz teach synthetic check unlabelled '+row.id);
  if(!t.en.includes('Trap:')||!t.de.includes('Falle:')
      ||!t.en.includes('Does not prove:')||!t.de.includes('Beweist nicht:')
      ||!t.en.includes('Next step:')||!t.de.includes('Nächster Schritt:'))
   throw new Error('quiz teach trap/does-not-prove/next-step missing '+row.id);
  if(!(t.en.indexOf('Does not prove:')<t.en.indexOf('Next step:'))
      ||!(t.de.indexOf('Beweist nicht:')<t.de.indexOf('Nächster Schritt:')))
   throw new Error('quiz teach does-not-prove not before next step '+row.id);
  seen.add(row.id);
  row.whyEn+='\n'+t.en;row.whyDe+='\n'+t.de;
  row.meta+=' · teach depth EN/DE · does-not-prove depth EN/DE';}
 for(const id of Object.keys(qt))
  if(!seen.has(id))throw new Error('quiz teach id has no datadepth quiz row '+id);
 for(const row of pack0.quiz){if(row.route!=='datadepth')continue;
  if(!row.meta.includes('does-not-prove depth EN/DE')
      ||!row.whyEn.includes('Trap:')||!row.whyDe.includes('Falle:')
      ||!row.whyEn.includes('Does not prove:')
      ||!row.whyDe.includes('Beweist nicht:')
      ||!row.whyEn.includes('EXAMPLE_NOT_MEASUREMENT')
      ||!row.whyDe.includes('EXAMPLE_NOT_MEASUREMENT')
      ||!row.whyEn.includes('Next step:')
      ||!row.whyDe.includes('Nächster Schritt:'))
   throw new Error('quiz row without teach depth '+row.id);}}
// Specialist quiz teach depth (content/data lane 2026-12-26b): the 42
// specialist licencepath quiz rows were the last quiz set without a
// labelled Trap/Falle, synthetic check or next step (0/42, whyEn
// 16-30w explanation-only) while datadepth quiz carried 40/40. Same
// fail-closed gate; closing invariant refuses any licencepath row
// left without trap, label or next step in either language, so every
// quiz reveal now ends in a route on, never a dead end.
{const st=read('specialist-quiz-teach.json').teach;
 const seen=new Set();
 for(const row of pack0.quiz){if(row.route!=='licencepath')continue;
  const t=st[row.id];
  if(!t||!t.en||!t.de)throw new Error('specialist quiz teach EN/DE missing '+row.id);
  if(!t.en.includes('EXAMPLE_NOT_MEASUREMENT')||!t.de.includes('EXAMPLE_NOT_MEASUREMENT'))
   throw new Error('specialist quiz teach synthetic check unlabelled '+row.id);
  if(!t.en.includes('Trap:')||!t.de.includes('Falle:')
      ||!t.en.includes('Does not prove:')||!t.de.includes('Beweist nicht:')
      ||!t.en.includes('Next step:')||!t.de.includes('Nächster Schritt:'))
   throw new Error('specialist quiz teach trap/does-not-prove/next-step missing '+row.id);
  if(t.en.indexOf('Trap:')>t.en.indexOf('Next step:')
      ||t.de.indexOf('Falle:')>t.de.indexOf('Nächster Schritt:')
      ||t.en.indexOf('Does not prove:')>t.en.indexOf('Next step:')
      ||t.de.indexOf('Beweist nicht:')>t.de.indexOf('Nächster Schritt:'))
   throw new Error('specialist quiz teach trap/does-not-prove after next-step '+row.id);
  seen.add(row.id);
  row.whyEn+='\n'+t.en;row.whyDe+='\n'+t.de;
  row.meta+=' · specialist teach depth EN/DE · does-not-prove depth EN/DE';}
 for(const id of Object.keys(st))
  if(!seen.has(id))throw new Error('specialist quiz teach id has no licencepath quiz row '+id);
 for(const row of pack0.quiz){if(row.route!=='licencepath')continue;
  if(!row.meta.includes('does-not-prove depth EN/DE')
      ||!row.whyEn.includes('Trap:')||!row.whyDe.includes('Falle:')
      ||!row.whyEn.includes('Does not prove:')
      ||!row.whyDe.includes('Beweist nicht:')
      ||!row.whyEn.includes('EXAMPLE_NOT_MEASUREMENT')
      ||!row.whyDe.includes('EXAMPLE_NOT_MEASUREMENT')
      ||!row.whyEn.includes('Next step:')
      ||!row.whyDe.includes('Nächster Schritt:'))
   throw new Error('specialist quiz row without teach depth '+row.id);}}
// Quiz envelope header (content/data lane D 2026-12-26): quiz was
// the last pack section with no Inputs/Refuse/Next-check envelope
// header (0/82) after guided 22/22, unguided 7/7, explainers 30/30,
// examples 26/26, artefacts 19/19, vocabulary 62/62 and engine
// cards 15/15. Individualised digit-free header fields in
// quiz-envelope.json are prepended to whyEn/whyDe after both quiz
// teach blocks; fails closed on missing/extra id, missing field, or
// header out of order before Trap/Falle in either language.
{const qe=read('quiz-envelope.json').envelope;
 const seen=new Set();
 for(const row of pack0.quiz){const t=qe[row.id];
  if(!t)throw new Error('quiz envelope header missing '+row.id);
  for(const k of['inputsEn','refuseEn','nextCheckEn',
      'inputsDe','refuseDe','nextCheckDe'])
   if(!t[k])throw new Error('quiz envelope header field missing '
    +row.id+' '+k);
  seen.add(row.id);
  row.whyEn='Inputs: '+t.inputsEn+'\nRefuse: '+t.refuseEn
   +'\nNext check: '+t.nextCheckEn+'\n'+row.whyEn;
  row.whyDe='Eingaben: '+t.inputsDe+'\nAblehnung: '+t.refuseDe
   +'\nNächste Prüfung: '+t.nextCheckDe+'\n'+row.whyDe;
  row.meta+=' · envelope header EN/DE';}
 for(const id of Object.keys(qe))
  if(!seen.has(id))throw new Error('quiz envelope id has no quiz row '+id);
 const ordered=(body,labels)=>labels.every((l,i)=>
  body.indexOf(l)>=0&&(i===0||body.indexOf(labels[i-1])<body.indexOf(l)));
 for(const row of pack0.quiz)
  if(!row.meta.includes('envelope header EN/DE')
      ||!row.whyEn.startsWith('Inputs: ')
      ||!row.whyDe.startsWith('Eingaben: ')
      ||!ordered(row.whyEn,['Inputs:','Refuse:','Next check:','Trap:'])
      ||!ordered(row.whyDe,['Eingaben:','Ablehnung:','Nächste Prüfung:','Falle:']))
   throw new Error('quiz row without envelope header '+row.id);}
// Quiz second-read depth (quiz second-read lane 2026-12-27): quiz was
// the last pack section without a labelled Second read/Zweite
// Lektüre segment (0/82; pack-wide 181/263), so a wrong answer ended
// at the explanation with no blind re-answer protocol. Individualised
// digit-free protocols in quiz-second-read.json are inserted after
// Does not prove/Beweist nicht and before Next step/Nächster Schritt;
// fails closed on missing/extra id, missing language, or disorder.
{const sr=read('quiz-second-read.json').secondReads;
 const seen=new Set();
 for(const row of pack0.quiz){const t=sr[row.id];
  if(!t||!t.readEn||!t.readDe)
   throw new Error('quiz second read EN/DE missing '+row.id);
  if(/\d/.test(t.readEn)||/\d/.test(t.readDe))
   throw new Error('quiz second read not digit-free '+row.id);
  seen.add(row.id);
  if(!row.whyEn.includes(' Next step: ')
      ||!row.whyDe.includes(' Nächster Schritt: '))
   throw new Error('quiz row without next step for second read '+row.id);
  row.whyEn=row.whyEn.replace(' Next step: ',
    '\nSecond read: '+t.readEn+'\nNext step: ');
  row.whyDe=row.whyDe.replace(' Nächster Schritt: ',
    '\nZweite Lektüre: '+t.readDe+'\nNächster Schritt: ');
  row.meta+=' · second read EN/DE';}
 for(const id of Object.keys(sr))
  if(!seen.has(id))throw new Error('quiz second read id has no quiz row '+id);
 for(const row of pack0.quiz)
  if(!row.meta.includes('second read EN/DE')
      ||(row.whyEn.match(/^Second read: /gm)||[]).length!==1
      ||(row.whyDe.match(/^Zweite Lektüre: /gm)||[]).length!==1
      ||!(row.whyEn.indexOf('Does not prove:')
          <row.whyEn.indexOf('Second read:')
          &&row.whyEn.indexOf('Second read:')
          <row.whyEn.indexOf('Next step:'))
      ||!(row.whyDe.indexOf('Beweist nicht:')
          <row.whyDe.indexOf('Zweite Lektüre:')
          &&row.whyDe.indexOf('Zweite Lektüre:')
          <row.whyDe.indexOf('Nächster Schritt:')))
   throw new Error('quiz row without second read depth '+row.id);}
// Example trap depth (content/data lane 2026-12-26): the 26 worked-
// example rows carried Read it / Synthetic check / Does not prove /
// Next step but no labelled Trap/Falle (0/26), unlike explainers
// (30/30) and datadepth quiz (40/40). Individualised trap + synthetic
// check + next step appended after all rows are assembled; fails
// closed like the quiz gate, and the closing invariant refuses any
// example row left without trap, label or next step in either language.
{const wt=read('example-teach.json').teach;
 const seen=new Set();
 for(const row of pack0.examples){const t=wt[row.id];
  if(!t||!t.en||!t.de)throw new Error('example teach EN/DE missing '+row.id);
  if(!t.en.includes('EXAMPLE_NOT_MEASUREMENT')||!t.de.includes('EXAMPLE_NOT_MEASUREMENT'))
   throw new Error('example teach synthetic check unlabelled '+row.id);
  if(!t.en.includes('Trap:')||!t.de.includes('Falle:')
      ||!t.en.includes('Next step:')||!t.de.includes('Nächster Schritt:'))
   throw new Error('example teach trap/next-step missing '+row.id);
  seen.add(row.id);
  row.bodyEn+='\n'+t.en;row.bodyDe+='\n'+t.de;
  row.meta+=' · trap depth EN/DE';}
 for(const id of Object.keys(wt))
  if(!seen.has(id))throw new Error('example teach id has no example row '+id);
 for(const row of pack0.examples)
  if(!row.meta.includes('trap depth EN/DE')
      ||!row.bodyEn.includes('Trap:')||!row.bodyDe.includes('Falle:')
      ||!row.bodyEn.includes('EXAMPLE_NOT_MEASUREMENT')
      ||!row.bodyDe.includes('EXAMPLE_NOT_MEASUREMENT')
      ||!row.bodyEn.includes('Next step:')
      ||!row.bodyDe.includes('Nächster Schritt:'))
   throw new Error('example row without trap depth '+row.id);}
// Example envelope header (content/data lane D 2026-12-26): after
// guided 22/22, unguided 7/7, engine cards 15/15 and artefacts
// 19/19, the 26 worked examples had no Inputs/Refuse/Next check
// declaration (0/26 EN+DE; vocabulary 0/62 and explainer Inputs
// 0/30 remain), yet a worked example is where inputs and refusal
// must be declared before the toy arithmetic is read as a method.
// Individualised header fields in example-envelope.json are inserted
// at the top of each body; the block fails closed on missing/extra
// id or field, and the closing invariant refuses any row whose
// header is missing or out of order before Trap/Falle in either
// language.
{const xe=read('example-envelope.json').envelope;
 const seen=new Set();
 for(const row of pack0.examples){const t=xe[row.id];
  if(!t)throw new Error('example envelope header missing '+row.id);
  for(const k of['inputsEn','refuseEn','nextCheckEn','inputsDe','refuseDe','nextCheckDe'])
   if(!t[k])throw new Error('example envelope header field missing '+row.id+' '+k);
  seen.add(row.id);
  row.bodyEn='Inputs: '+t.inputsEn+'\nRefuse: '+t.refuseEn
   +'\nNext check: '+t.nextCheckEn+'\n'+row.bodyEn;
  row.bodyDe='Eingaben: '+t.inputsDe+'\nAblehnung: '+t.refuseDe
   +'\nNächste Prüfung: '+t.nextCheckDe+'\n'+row.bodyDe;
  row.meta+=' · envelope header EN/DE';}
 for(const id of Object.keys(xe))
  if(!seen.has(id))throw new Error('example envelope id has no example row '+id);
 const ordered=(body,labels)=>labels.every((l,i)=>
  body.indexOf(l)>=0&&(i===0||body.indexOf(labels[i-1])<body.indexOf(l)));
 for(const row of pack0.examples)
  if(!row.meta.includes('envelope header EN/DE')
      ||!row.bodyEn.startsWith('Inputs: ')
      ||!row.bodyDe.startsWith('Eingaben: ')
      ||!ordered(row.bodyEn,['Inputs:','Refuse:','Next check:','Trap:'])
      ||!ordered(row.bodyDe,['Eingaben:','Ablehnung:','Nächste Prüfung:','Falle:']))
   throw new Error('example row without envelope header '+row.id);}
// Guided worked-example depth (content/data lane D 2026-12-26): only
// 6/22 guided rows carried a Worked example:/Rechenbeispiel: segment
// and those six were bare worked-example ids (we-xg-sum, we-ppda, ...)
// with no numbers, method or next step in the body itself.
// Individualised examples EN+DE in guided-worked-examples.json now
// cover all 22 rows: the 16 missing segments are inserted before the
// Next step line and the 6 id pointers are replaced by full text
// (id and graded-artefact pointer preserved). Every example carries
// illustrative numbers labelled EXAMPLE_NOT_MEASUREMENT; the block
// fails closed on missing/extra id, missing EN/DE field, unlabelled
// or digit-free text, duplicated text, or a Next step line that does
// not match exactly once, and the closing invariant refuses any
// guided row whose worked example is not the sourced text.
{const gw=read('guided-worked-examples.json').workedExamples;
 const seen=new Set();
 for(const k of['exampleEn','exampleDe']){
  const vals=Object.values(gw).map(t=>t[k]);
  if(new Set(vals).size!==vals.length)
   throw new Error('guided worked example not individualised '+k);}
 const insert=(body,label,nextLabel,text,id)=>{
  const hits=body.match(new RegExp('^'+nextLabel+': ','gm'))||[];
  if(hits.length!==1)
   throw new Error('guided worked example next-step count '+id+' '+hits.length);
  return body.replace('\n'+nextLabel+': ','\n'+label+': '+text+'\n'+nextLabel+': ');};
 for(const row of pack0.guided){const t=gw[row.id];
  if(!t)throw new Error('guided worked example missing '+row.id);
  for(const k of['exampleEn','exampleDe']){
   if(!t[k])throw new Error('guided worked example field missing '+row.id+' '+k);
   if(!t[k].includes('EXAMPLE_NOT_MEASUREMENT')||!/\d/.test(t[k]))
    throw new Error('guided worked example unlabelled or digit-free '+row.id+' '+k);}
  seen.add(row.id);
  const artEn=row.bodyEn.match(/\nWorked example: \S+ · Artefact: (\S+)$/);
  const artDe=row.bodyDe.match(/\nRechenbeispiel: \S+ · Artefakt: (\S+)$/);
  if(Boolean(artEn)!==Boolean(artDe))
   throw new Error('guided worked example pointer mismatch '+row.id);
  if(artEn){
   row.bodyEn=row.bodyEn.replace(/\nWorked example: \S+ · Artefact: \S+$/,'');
   row.bodyDe=row.bodyDe.replace(/\nRechenbeispiel: \S+ · Artefakt: \S+$/,'');}
  row.bodyEn=insert(row.bodyEn,'Worked example','Next step',
   t.exampleEn+(artEn?' · Artefact: '+artEn[1]:''),row.id);
  row.bodyDe=insert(row.bodyDe,'Rechenbeispiel','Nächster Schritt',
   t.exampleDe+(artDe?' · Artefakt: '+artDe[1]:''),row.id);
  row.meta+=' · worked example EN/DE';}
 for(const id of Object.keys(gw))
  if(!seen.has(id))throw new Error('guided worked example id has no guided row '+id);
 for(const row of pack0.guided){const t=gw[row.id];
  if(!row.meta.includes('worked example EN/DE')
      ||!row.bodyEn.includes('\nWorked example: '+t.exampleEn)
      ||!row.bodyDe.includes('\nRechenbeispiel: '+t.exampleDe)
      ||(row.bodyEn.match(/^Worked example: /gm)||[]).length!==1
      ||(row.bodyDe.match(/^Rechenbeispiel: /gm)||[]).length!==1)
   throw new Error('guided row without worked example depth '+row.id);}}
// Engine second-read depth (content/data lane 2026-12-26): no engine
// card carried a labelled Second read:/Zweite Lektüre: segment as its
// own line (0/15 EN, 0/15 DE); only the 5 challenge cards mentioned a
// second read inside their Inputs line, with no re-read order, rival
// explanation or kill condition. Individualised protocols EN+DE in
// engine-second-read.json now cover all 15 cards, inserted before the
// Use:/Nutzen: teach paragraph so the route stays Inputs -> Refuse ->
// Next check -> First explainer -> Second read -> Use. Digit-free
// (protocols, not statistics; training rows keep honesty labels
// only). The block fails closed on missing/extra id, missing EN/DE
// field, digit-bearing or duplicated text, or a Use line that does
// not match exactly once, and the closing invariant refuses any
// engine row whose second read is not the sourced text exactly once.
{const sr=read('engine-second-read.json').secondReads;
 const seen=new Set();
 for(const k of['readEn','readDe']){
  const vals=Object.values(sr).map(t=>t[k]);
  if(new Set(vals).size!==vals.length)
   throw new Error('engine second read not individualised '+k);}
 const insert=(body,label,useLabel,text,id)=>{
  const hits=body.match(new RegExp('^'+useLabel+': ','gm'))||[];
  if(hits.length!==1)
   throw new Error('engine second read use count '+id+' '+hits.length);
  return body.replace('\n'+useLabel+': ','\n'+label+': '+text+'\n'+useLabel+': ');};
 for(const row of pack0.engineCards){const t=sr[row.id];
  if(!t)throw new Error('engine second read missing '+row.id);
  for(const k of['readEn','readDe']){
   if(!t[k])throw new Error('engine second read field missing '+row.id+' '+k);
   if(/\d/.test(t[k]))
    throw new Error('engine second read digit-bearing '+row.id+' '+k);}
  seen.add(row.id);
  row.bodyEn=insert(row.bodyEn,'Second read','Use',t.readEn,row.id);
  row.bodyDe=insert(row.bodyDe,'Zweite Lektüre','Nutzen',t.readDe,row.id);
  row.meta+=' · second read EN/DE';}
 for(const id of Object.keys(sr))
  if(!seen.has(id))throw new Error('engine second read id has no engine row '+id);
 for(const row of pack0.engineCards){const t=sr[row.id];
  if(!row.meta.includes('second read EN/DE')
      ||!row.bodyEn.includes('\nSecond read: '+t.readEn+'\nUse: ')
      ||!row.bodyDe.includes('\nZweite Lektüre: '+t.readDe+'\nNutzen: ')
      ||(row.bodyEn.match(/^Second read: /gm)||[]).length!==1
      ||(row.bodyDe.match(/^Zweite Lektüre: /gm)||[]).length!==1)
   throw new Error('engine row without second read depth '+row.id);}}
// Explainer second-read depth (content/data lane 2026-12-27): after the
// engine cards reached Second read 15/15, the 30 metric explainers were
// the largest metric-read pack section with no labelled Second read:/
// Zweite Lektüre: segment (0/30 EN, 0/30 DE); Check yourself asked one
// question but gave no re-read order, rival explanation or kill
// condition. Individualised protocols EN+DE in
// explainer-second-read.json now cover all 30 rows, inserted before the
// Use:/Nutzen: teach paragraph so the route stays Inputs -> Means ->
// Does not prove -> Next check -> Refusal -> Second read -> Use.
// Digit-free (protocols, not statistics; training rows keep honesty
// labels only, no load/medical claim). The block fails closed on
// missing/extra id, missing EN/DE field, digit-bearing or duplicated
// text, or a Use line that does not match exactly once, and the closing
// invariant refuses any explainer row whose second read is not the
// sourced text exactly once.
{const sr=read('explainer-second-read.json').secondReads;
 const seen=new Set();
 for(const k of['readEn','readDe']){
  const vals=Object.values(sr).map(t=>t[k]);
  if(new Set(vals).size!==vals.length)
   throw new Error('explainer second read not individualised '+k);}
 const insert=(body,label,useLabel,text,id)=>{
  const hits=body.match(new RegExp('^'+useLabel+': ','gm'))||[];
  if(hits.length!==1)
   throw new Error('explainer second read use count '+id+' '+hits.length);
  return body.replace('\n'+useLabel+': ','\n'+label+': '+text+'\n'+useLabel+': ');};
 for(const row of pack0.explainers){const t=sr[row.id];
  if(!t)throw new Error('explainer second read missing '+row.id);
  for(const k of['readEn','readDe']){
   if(!t[k])throw new Error('explainer second read field missing '+row.id+' '+k);
   if(/\d/.test(t[k]))
    throw new Error('explainer second read digit-bearing '+row.id+' '+k);}
  seen.add(row.id);
  row.bodyEn=insert(row.bodyEn,'Second read','Use',t.readEn,row.id);
  row.bodyDe=insert(row.bodyDe,'Zweite Lektüre','Nutzen',t.readDe,row.id);
  row.meta+=' · second read EN/DE';}
 for(const id of Object.keys(sr))
  if(!seen.has(id))throw new Error('explainer second read id has no explainer row '+id);
 for(const row of pack0.explainers){const t=sr[row.id];
  if(!row.meta.includes('second read EN/DE')
      ||!row.bodyEn.includes('\nSecond read: '+t.readEn+'\nUse: ')
      ||!row.bodyDe.includes('\nZweite Lektüre: '+t.readDe+'\nNutzen: ')
      ||(row.bodyEn.match(/^Second read: /gm)||[]).length!==1
      ||(row.bodyDe.match(/^Zweite Lektüre: /gm)||[]).length!==1)
   throw new Error('explainer row without second read depth '+row.id);}}
// Example second-read depth (content/data lane 2026-12-27): after the
// explainers reached Second read 30/30, the 26 worked examples were
// the next metric-read pack section with no labelled Second read:/
// Zweite Lektüre: segment (0/26 EN, 0/26 DE); Next check asked for a
// hand recompute but named no rival denominator or kill condition.
// Individualised protocols EN+DE in example-second-read.json now
// cover all 26 rows, inserted before the Trap:/Falle: teach
// paragraph so the route stays Inputs -> Refuse -> Next check ->
// arithmetic -> Read it -> Does not prove -> Second read -> Trap.
// Digit-free (protocols, not statistics; training rows keep honesty
// labels only, no load/medical claim). The block fails closed on
// missing/extra id, missing EN/DE field, digit-bearing or duplicated
// text, or a Trap line that does not match exactly once, and the
// closing invariant refuses any example row whose second read is
// not the sourced text exactly once.
{const sr=read('example-second-read.json').secondReads;
 const seen=new Set();
 for(const k of['readEn','readDe']){
  const vals=Object.values(sr).map(t=>t[k]);
  if(new Set(vals).size!==vals.length)
   throw new Error('example second read not individualised '+k);}
 const insert=(body,label,trapLabel,text,id)=>{
  const hits=body.match(new RegExp('^'+trapLabel+': ','gm'))||[];
  if(hits.length!==1)
   throw new Error('example second read trap count '+id+' '+hits.length);
  return body.replace('\n'+trapLabel+': ','\n'+label+': '+text+'\n'+trapLabel+': ');};
 for(const row of pack0.examples){const t=sr[row.id];
  if(!t)throw new Error('example second read missing '+row.id);
  for(const k of['readEn','readDe']){
   if(!t[k])throw new Error('example second read field missing '+row.id+' '+k);
   if(/\d/.test(t[k]))
    throw new Error('example second read digit-bearing '+row.id+' '+k);}
  seen.add(row.id);
  row.bodyEn=insert(row.bodyEn,'Second read','Trap',t.readEn,row.id);
  row.bodyDe=insert(row.bodyDe,'Zweite Lektüre','Falle',t.readDe,row.id);
  row.meta+=' · second read EN/DE';}
 for(const id of Object.keys(sr))
  if(!seen.has(id))throw new Error('example second read id has no example row '+id);
 for(const row of pack0.examples){const t=sr[row.id];
  if(!row.meta.includes('second read EN/DE')
      ||!row.bodyEn.includes('\nSecond read: '+t.readEn+'\nTrap: ')
      ||!row.bodyDe.includes('\nZweite Lektüre: '+t.readDe+'\nFalle: ')
      ||(row.bodyEn.match(/^Second read: /gm)||[]).length!==1
      ||(row.bodyDe.match(/^Zweite Lektüre: /gm)||[]).length!==1)
   throw new Error('example row without second read depth '+row.id);}}
// Artefact second-read depth (content/data lane 2026-12-27): after the
// worked examples reached Second read 26/26, the 19 graded artefacts
// were the next metric-read pack section with no labelled Second
// read:/Zweite Lektüre: segment (0/19 EN, 0/19 DE); Next check asked
// for a re-run but a self-grade had no blind re-grade order, rival
// reading or kill condition. Individualised re-grade protocols EN+DE
// in artefact-second-read.json now cover all 19 rows, inserted
// before the Worked excerpt:/Arbeitsauszug: teach paragraph so the
// reader re-grades blind before comparing with the worked grade and
// the route stays Inputs -> Refuse -> Next check -> brief -> Rubric
// -> Second read -> worked excerpt -> Trap -> Next step. Digit-free
// (protocols, not statistics; self-graded, no mentor/accreditation
// claimed). The block fails closed on missing/extra id, missing
// EN/DE field, digit-bearing or duplicated text, or a worked-excerpt
// line that does not match exactly once, and the closing invariant
// refuses any artefact row whose second read is not the sourced text
// exactly once.
{const sr=read('artefact-second-read.json').secondReads;
 const seen=new Set();
 for(const k of['readEn','readDe']){
  const vals=Object.values(sr).map(t=>t[k]);
  if(new Set(vals).size!==vals.length)
   throw new Error('artefact second read not individualised '+k);}
 const insert=(body,label,teachLabel,text,id)=>{
  const hits=body.match(new RegExp('^'+teachLabel,'gm'))||[];
  if(hits.length!==1)
   throw new Error('artefact second read teach count '+id+' '+hits.length);
  return body.replace('\n'+teachLabel,
   '\n'+label+': '+text+'\n'+teachLabel);};
 for(const row of pack0.artefacts){const t=sr[row.id];
  if(!t)throw new Error('artefact second read missing '+row.id);
  for(const k of['readEn','readDe']){
   if(!t[k])throw new Error('artefact second read field missing '+row.id+' '+k);
   if(/\d/.test(t[k]))
    throw new Error('artefact second read digit-bearing '+row.id+' '+k);}
  seen.add(row.id);
  row.bodyEn=insert(row.bodyEn,'Second read','Worked excerpt — ',t.readEn,row.id);
  row.bodyDe=insert(row.bodyDe,'Zweite Lektüre','Arbeitsauszug — ',t.readDe,row.id);
  row.meta+=' · second read EN/DE';}
 for(const id of Object.keys(sr))
  if(!seen.has(id))throw new Error('artefact second read id has no artefact row '+id);
 for(const row of pack0.artefacts){const t=sr[row.id];
  if(!row.meta.includes('second read EN/DE')
      ||!row.bodyEn.includes('\nSecond read: '+t.readEn+'\nWorked excerpt — ')
      ||!row.bodyDe.includes('\nZweite Lektüre: '+t.readDe+'\nArbeitsauszug — ')
      ||(row.bodyEn.match(/^Second read: /gm)||[]).length!==1
      ||(row.bodyDe.match(/^Zweite Lektüre: /gm)||[]).length!==1)
   throw new Error('artefact row without second read depth '+row.id);}}
// Guided second-read depth (content/data lane 2026-12-27): after the
// artefacts reached Second read 19/19, the 22 guided modules were the
// next metric-read pack section with no labelled Second read:/Zweite
// Lektüre: segment (0/22 EN, 0/22 DE); Commit before reveal asked for
// an answer but named no blind re-read order, rival reading or kill
// condition before the worked example is opened. Individualised
// protocols EN+DE in guided-second-read.json now cover all 22 rows,
// inserted before the Worked example:/Rechenbeispiel: segment so the
// reader re-reads blind before the reveal and the route stays
// Inputs -> Refuse -> Next check -> teach -> Second read -> worked
// example -> Next step. Digit-free (protocols, not statistics;
// self-checked, no mentor/accreditation claimed). The block fails
// closed on missing/extra id, missing EN/DE field, digit-bearing or
// duplicated text, or a worked-example line that does not match
// exactly once, and the closing invariant refuses any guided row
// whose second read is not the sourced text exactly once.
{const sr=read('guided-second-read.json').secondReads;
 const seen=new Set();
 for(const k of['readEn','readDe']){
  const vals=Object.values(sr).map(t=>t[k]);
  if(new Set(vals).size!==vals.length)
   throw new Error('guided second read not individualised '+k);}
 const insert=(body,label,workedLabel,text,id)=>{
  const hits=body.match(new RegExp('^'+workedLabel+': ','gm'))||[];
  if(hits.length!==1)
   throw new Error('guided second read worked count '+id+' '+hits.length);
  return body.replace('\n'+workedLabel+': ',
   '\n'+label+': '+text+'\n'+workedLabel+': ');};
 for(const row of pack0.guided){const t=sr[row.id];
  if(!t)throw new Error('guided second read missing '+row.id);
  for(const k of['readEn','readDe']){
   if(!t[k])throw new Error('guided second read field missing '+row.id+' '+k);
   if(/\d/.test(t[k]))
    throw new Error('guided second read digit-bearing '+row.id+' '+k);}
  seen.add(row.id);
  row.bodyEn=insert(row.bodyEn,'Second read','Worked example',t.readEn,row.id);
  row.bodyDe=insert(row.bodyDe,'Zweite Lektüre','Rechenbeispiel',t.readDe,row.id);
  row.meta+=' · second read EN/DE';}
 for(const id of Object.keys(sr))
  if(!seen.has(id))throw new Error('guided second read id has no guided row '+id);
 for(const row of pack0.guided){const t=sr[row.id];
  if(!row.meta.includes('second read EN/DE')
      ||!row.bodyEn.includes('\nSecond read: '+t.readEn+'\nWorked example: ')
      ||!row.bodyDe.includes('\nZweite Lektüre: '+t.readDe+'\nRechenbeispiel: ')
      ||(row.bodyEn.match(/^Second read: /gm)||[]).length!==1
      ||(row.bodyDe.match(/^Zweite Lektüre: /gm)||[]).length!==1)
   throw new Error('guided row without second read depth '+row.id);}}
// Unguided second-read depth (content/data lane 2026-12-27): after
// the guided modules reached Second read 22/22, the 7 unguided
// protocols were the next metric-read pack section with no labelled
// Second read:/Zweite Lektüre: segment (0/7 EN, 0/7 DE); Commit
// before reveal asked for a falsifier but named no blind re-read
// order, rival reading or kill condition before the next step is
// taken. Individualised protocols EN+DE in
// unguided-second-read.json now cover all 7 rows, inserted after
// Commit before reveal and before the Next step:/Nächster Schritt:
// line where the row carries one at line start (5 rows); the
// checklist v3 pair carries its next step as a numbered step, so
// the segment closes the body after Commit there. Digit-free
// (protocols, not statistics; self-checked, no mentor/accreditation
// claimed). The block fails closed on missing/extra id, missing
// EN/DE field, digit-bearing or duplicated text, a Commit line that
// does not match exactly once, or a next-step anchor count above
// one, and the closing invariant refuses any unguided row whose
// second read is not the sourced text exactly once in position.
{const sr=read('unguided-second-read.json').secondReads;
 const seen=new Set();
 for(const k of['readEn','readDe']){
  const vals=Object.values(sr).map(t=>t[k]);
  if(new Set(vals).size!==vals.length)
   throw new Error('unguided second read not individualised '+k);}
 const insert=(body,label,commitLabel,nextLabel,text,id)=>{
  const commits=body.match(new RegExp('^'+commitLabel+': ','gm'))||[];
  if(commits.length!==1)
   throw new Error('unguided second read commit count '+id+' '+commits.length);
  const hits=body.match(new RegExp('^'+nextLabel+': ','gm'))||[];
  if(hits.length>1)
   throw new Error('unguided second read next-step count '+id+' '+hits.length);
  if(hits.length===1)
   return body.replace('\n'+nextLabel+': ',
    '\n'+label+': '+text+'\n'+nextLabel+': ');
  return body+'\n'+label+': '+text;};
 for(const row of pack0.unguided){const t=sr[row.id];
  if(!t)throw new Error('unguided second read missing '+row.id);
  for(const k of['readEn','readDe']){
   if(!t[k])throw new Error('unguided second read field missing '+row.id+' '+k);
   if(/\d/.test(t[k]))
    throw new Error('unguided second read digit-bearing '+row.id+' '+k);}
  seen.add(row.id);
  row.bodyEn=insert(row.bodyEn,'Second read','Commit before reveal',
   'Next step',t.readEn,row.id);
  row.bodyDe=insert(row.bodyDe,'Zweite Lektüre',
   'Vor der Auflösung festlegen','Nächster Schritt',t.readDe,row.id);
  row.meta+=' · second read EN/DE';}
 for(const id of Object.keys(sr))
  if(!seen.has(id))throw new Error('unguided second read id has no unguided row '+id);
 for(const row of pack0.unguided){const t=sr[row.id];
  const enOk=row.bodyEn.includes('\nSecond read: '+t.readEn+'\nNext step: ')
   ||row.bodyEn.endsWith('\nSecond read: '+t.readEn);
  const deOk=row.bodyDe.includes('\nZweite Lektüre: '+t.readDe+'\nNächster Schritt: ')
   ||row.bodyDe.endsWith('\nZweite Lektüre: '+t.readDe);
  if(!row.meta.includes('second read EN/DE')||!enOk||!deOk
      ||(row.bodyEn.match(/^Second read: /gm)||[]).length!==1
      ||(row.bodyDe.match(/^Zweite Lektüre: /gm)||[]).length!==1
      ||row.bodyEn.indexOf('Commit before reveal:')
        >row.bodyEn.indexOf('Second read:')
      ||row.bodyDe.indexOf('Vor der Auflösung festlegen:')
        >row.bodyDe.indexOf('Zweite Lektüre:'))
   throw new Error('unguided row without second read depth '+row.id);}}
// Vocabulary second-read depth, forecast/inference cluster
// (content/data lane 2026-12-27): after unguided reached Second
// read 7/7, vocabulary (0/62) and quiz (0/82) were the only pack
// sections left without a labelled segment. Vocabulary rows are
// definition rows, so the shape is blind recall, not a metric
// re-read: cover the definition, recall it in own words, name a
// match moment it changes, name the near-neighbour term it is
// confused with and the deciding difference, then reveal and
// record the miss. Slices cover the 20 forecast/inference terms,
// the 14 data/provenance and 11 tracking/validation terms, and
// finally the 17 recruitment/role terms in
// vocabulary-second-read.json (62/62 vocabulary, pack-wide
// 181/263); only quiz (0/82) stays uncovered and the closing
// invariant refuses a segment or meta stamp on any uncovered
// row, so the denominator cannot drift. Inserted after Trap:/Falle: and before the inline
// Next step:/Nächster Schritt: that closes the teach paragraph.
// Digit-free (protocols, not statistics; self-checked, German
// CHECKED_PERSONAL_USE, no mentor/accreditation claimed). The
// block fails closed on a count/key mismatch, an id with no
// vocabulary row, a missing EN/DE field, digit-bearing or
// duplicated text, or a trap/next-step anchor that does not
// match exactly once.
{const src=read('vocabulary-second-read.json');const sr=src.secondReads;
 if(src.count!==Object.keys(sr).length)
  throw new Error('vocabulary second read count mismatch');
 const seen=new Set();
 for(const k of['readEn','readDe']){
  const vals=Object.values(sr).map(t=>t[k]);
  if(new Set(vals).size!==vals.length)
   throw new Error('vocabulary second read not individualised '+k);}
 const insert=(body,label,trapLabel,nextLabel,text,id)=>{
  const traps=body.split(trapLabel+': ').length-1;
  if(traps!==1)
   throw new Error('vocabulary second read trap count '+id+' '+traps);
  const hits=body.split(' '+nextLabel+': ').length-1;
  if(hits!==1)
   throw new Error('vocabulary second read next-step count '+id+' '+hits);
  return body.replace(' '+nextLabel+': ',
   '\n'+label+': '+text+'\n'+nextLabel+': ');};
 for(const row of pack0.vocabulary){const t=sr[row.id];if(!t)continue;
  for(const k of['readEn','readDe']){
   if(!t[k])throw new Error('vocabulary second read field missing '+row.id+' '+k);
   if(/\d/.test(t[k]))
    throw new Error('vocabulary second read digit-bearing '+row.id+' '+k);}
  seen.add(row.id);
  row.bodyEn=insert(row.bodyEn,'Second read','Trap','Next step',t.readEn,row.id);
  row.bodyDe=insert(row.bodyDe,'Zweite Lektüre','Falle','Nächster Schritt',t.readDe,row.id);
  row.meta+=' · second read EN/DE';}
 for(const id of Object.keys(sr))
  if(!seen.has(id))throw new Error('vocabulary second read id has no vocabulary row '+id);
 for(const row of pack0.vocabulary){const t=sr[row.id];
  if(!t){
   if(row.meta.includes('second read EN/DE')
       ||row.bodyEn.includes('Second read:')
       ||row.bodyDe.includes('Zweite Lektüre:'))
    throw new Error('uncovered vocabulary row carries second read '+row.id);
   continue;}
  if(!row.meta.includes('second read EN/DE')
      ||!row.bodyEn.includes('\nSecond read: '+t.readEn+'\nNext step: ')
      ||!row.bodyDe.includes('\nZweite Lektüre: '+t.readDe+'\nNächster Schritt: ')
      ||(row.bodyEn.match(/^Second read: /gm)||[]).length!==1
      ||(row.bodyDe.match(/^Zweite Lektüre: /gm)||[]).length!==1
      ||row.bodyEn.indexOf('Trap:')>row.bodyEn.indexOf('Second read:')
      ||row.bodyDe.indexOf('Falle:')>row.bodyDe.indexOf('Zweite Lektüre:'))
   throw new Error('vocabulary row without second read depth '+row.id);}}
const pack={schema:'trequo.data-depth/1',
 honesty:{en:'Trequo-authored teaching content. Synthetic/toy numbers only, labelled EXAMPLE_NOT_MEASUREMENT. German: CHECKED_PERSONAL_USE (checked for personal use). No licensed data, no fabricated identities, self-graded artefacts. Refusals name the reason and the route on — no dead ends.',
  de:'Von Trequo verfasste Lerninhalte. Nur synthetische/Spielzahlen, als EXAMPLE_NOT_MEASUREMENT gekennzeichnet. Deutsch: CHECKED_PERSONAL_USE (geprüft für persönliche Nutzung). Keine lizenzierten Daten, keine erfundenen Identitäten, selbstbewertete Artefakte. Ablehnungen nennen Grund und Weg weiter — keine Sackgassen.'},
 guided:pack0.guided,unguided:pack0.unguided,explainers:pack0.explainers,examples:pack0.examples,artefacts:pack0.artefacts,quiz:pack0.quiz,vocabulary:pack0.vocabulary,engineCards:pack0.engineCards};
const ids=new Set();for(const k of['guided','unguided','explainers','examples','artefacts','quiz','vocabulary','engineCards'])
 for(const i of pack[k]){if(ids.has(i.id))throw new Error('duplicate id '+i.id);ids.add(i.id);
  if(!i.titleEn||!i.titleDe||!i.route)throw new Error('incomplete '+i.id);}
// No dead ends: every pack route must be in DataDepthModel.NEXT_ROUTES,
// else DataDepthScreen suppresses the next-step button (v3 bug class).
const model=fs.readFileSync(path.join(__dirname,'..','android','app','src','main','java','com','pitchcraft','coach','DataDepthModel.java'),'utf8');
const allowed=new Set([...model.match(/NEXT_ROUTES = Arrays\.asList\(([\s\S]*?)\);/)[1].matchAll(/"([a-z]+)"/g)].map(m=>m[1]));
allowed.add('datadepth');
for(const k of['guided','unguided','explainers','examples','artefacts','quiz','vocabulary','engineCards'])
 for(const i of pack[k])if(!allowed.has(i.route))throw new Error('route not allowlisted '+i.id+' -> '+i.route);
const out=JSON.stringify(pack,null,1)+'\n';
// Content only: the Android asset is produced at build time from content/
// (copySingleSourceAssets, export-whitelist C-20); a committed/on-disk asset
// duplicate fails scripts/check_wireall_gates.py, so never write it here.
const outPath=path.join(__dirname,'..','content','data_depth_pack.json');
fs.mkdirSync(path.dirname(outPath),{recursive:true});fs.writeFileSync(outPath,out);
console.log('PASS guided='+guided.length+' unguided='+unguided.length+' explainers='+explainers.length+
 ' examples='+examples.length+' artefacts='+artefacts.length+' quiz='+quiz.length+' vocab='+vocabulary.length+' engines='+engineCards.length);
