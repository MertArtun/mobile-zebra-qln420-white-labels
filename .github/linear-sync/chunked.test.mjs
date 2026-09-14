import test from 'node:test';
import assert from 'node:assert/strict';
import {analyze,authorFor,applyPlan} from './sync.mjs';
import {splitCommit,mergeGroups,issueBatches} from './chunked.mjs';

const commit = {sha:'a'.repeat(40),author:{id:123,login:'ibrahimmalgir'},commit:{message:'shipping fix',author:{name:'ibrahim'}},files:[{filename:'main.cs',patch:'@@ -1 +1 @@\n-oldHandler();\n+newHandler();\n+extraGuard();'}]};
const item = {title:'Kargo kontrolü',summary:'Kargo kontrolü ve testleri eklendi.',status:'completed',confidence:0.98,existingIdentifier:null,evidence:[{path:'main.cs',quote:'+extraGuard();'}]};
const reply = value => ({ok:true,json:async()=>({message:{content:JSON.stringify(value)}})});
const manyIssues = () => Array.from({length:35},(_,i)=>({identifier:`FMN-${i}`,title:`Existing ${i}`,description:'All original context '.repeat(500),state:{name:'Done'}}));

test('Linear connected GitHub identity works without a repository map, including renamed login',()=>{
  const users=[{id:'person',name:'ibrahim malgir',active:true,gitHubUserId:'123'}];
  assert.equal(authorFor(commit,users,[]).id,'person');
  assert.equal(authorFor({...commit,author:{id:123,login:'new-login'}},users,[]).id,'person');
  assert.throws(()=>authorFor({...commit,author:{id:456,login:'unknown-account'}},users,[]),/Yazar eşlemesi/);
  assert.throws(()=>authorFor(commit,[{...users[0],active:false}],[]),/aktif/);
  assert.throws(()=>authorFor(commit,[...users,{...users[0],id:'other'}],[]),/tekil/);
  assert.equal(authorFor(commit,[{...users[0],gitHubUserId:null}],[{login:'ibrahimmalgir',linearId:'person'}]).id,'person');
  assert.equal(authorFor(commit,[{...users[0],gitHubUserId:'456'}],[]).id,'person');
  assert.throws(()=>authorFor(commit,[{...users[0],gitHubUserId:'456'}],[{login:'ibrahimmalgir',linearId:'missing'}]),/tekil/);
});

test('oversized issue history is fully scanned; a late-page match does not suppress extra work',async()=>{
  const issues=manyIssues(); const seen=[]; const calls=[];
  const result=await analyze(commit,issues,'http://127.0.0.1:11434','test',async(url,options)=>{
    const request=JSON.parse(options.body); const input=JSON.parse(request.messages[1].content); calls.push(input);
    assert.ok(request.messages[1].content.length<=120000);
    if(input.stage==='match') {
      seen.push(...input.existingIssues);
      return reply({matches:input.existingIssues.some(i=>i.identifier==='FMN-34')?[{workIndex:0,identifier:'FMN-34',coverage:'covered'}]:[]});
    }
    assert.deepEqual(input.existingIssues,[]);
    return reply({work:[{...item,title:'Mevcut kontrol',evidence:[{id:'f0:l2'}]},{...item,evidence:[{id:'f0:l3'}]}]});
  });
  assert.deepEqual(seen,issues.map(i=>({...i,state:i.state.name})));
  assert.ok(calls.filter(c=>c.stage==='match').length>1);
  assert.equal(result.work[0].existingIdentifier,'FMN-34');
  assert.equal(result.work[1].existingIdentifier,null);
  let writes=0;
  const applied=await applyPlan({plan:result,commit,repo:'FmnaShip/backend',person:{id:'person'},doneId:'done',issues,api:{linear:async()=>{writes++;}},dryRun:true});
  assert.deepEqual(applied.map(r=>r.status),['matched','would_create']);
  assert.equal(writes,0);
});

test('large same-file diff is preserved byte for byte and all fragments are consolidated',async()=>{
  const patch='@@ -0,0 +1,2400 @@\n'+Array.from({length:2400},(_,i)=>`+applyGuard${i}('${'x'.repeat(65)}');`).join('\n');
  const large={...commit,files:[{filename:'main.cs',patch}]};
  const chunks=splitCommit(large);
  assert.ok(chunks.length>1);
  assert.equal(chunks.flatMap(c=>c.files).map(f=>f.patch).join(''),patch);
  const seen=[]; let merged=0;
  const result=await analyze(large,[],'http://localhost:11434','test',async(url,options)=>{
    const request=JSON.parse(options.body); const input=JSON.parse(request.messages[1].content);
    assert.ok(request.messages[1].content.length<=120000);
    if(input.stage==='consolidate') {
      merged++;
      return reply({groups:[{members:input.work.map(w=>w.id),title:item.title,summary:item.summary}]});
    }
    seen.push(...input.commit.files.map(f=>f.patch));
    return reply({work:[{...item,evidence:[{id:input.evidenceCatalog[0].id}]}]});
  });
  assert.equal(seen.join(''),patch);
  assert.equal(merged,chunks.length-1);
  assert.equal(result.work.length,1);
  assert.equal(result.work[0].evidence.length,chunks.length);
  assert.ok(result.work[0].evidence.every(e=>patch.includes(e.quote)));
});

test('consolidation cannot omit or duplicate work, fabricate IDs or upgrade uncertain work',()=>{
  const work=[item,{...item,status:'uncertain',confidence:0.4}];
  const group={members:[0,1],title:item.title,summary:item.summary};
  const [merged]=mergeGroups([group],work);
  assert.equal(merged.status,'uncertain');assert.equal(merged.confidence,0.4);
  for(const members of [[0],[0,0],[0,2]]) assert.throws(()=>mergeGroups([{...group,members}],work));
});

test('a later matching API failure prevents returning a partial plan',async()=>{
  let pages=0;
  await assert.rejects(analyze(commit,manyIssues(),'http://localhost:11434','test',async(url,options)=>{
    const input=JSON.parse(JSON.parse(options.body).messages[1].content);
    if(input.stage==='match') { if(++pages===2) return {ok:false,status:503}; return reply({matches:[]}); }
    return reply({work:[{...item,evidence:[{id:'f0:l3'}]}]});
  }),/Ollama HTTP 503/);
  assert.equal(pages,2);
});

test('matching rejects fabricated IDs and ambiguous coverage stays review-required',async()=>{
  for(const mode of ['fabricated','ambiguous','possible']) {
    const request=analyze(commit,manyIssues(),'http://localhost:11434','test',async(url,options)=>{
      const input=JSON.parse(JSON.parse(options.body).messages[1].content);
      if(input.stage==='match') return reply({matches:mode==='fabricated'?[{workIndex:0,identifier:'FMN-999',coverage:'covered'}]:input.existingIssues.slice(0,mode==='ambiguous'?2:1).map(i=>({workIndex:0,identifier:i.identifier,coverage:mode==='possible'?'uncertain':'covered'}))});
      return reply({work:[{...item,evidence:[{id:'f0:l3'}]}]});
    });
    if(mode==='fabricated') await assert.rejects(request,/bilinmeyen/);
    else { const result=await request; assert.equal(result.work[0].status,'uncertain');assert.equal(result.work[0].existingIdentifier,null); }
  }
});

test('indivisible oversized records fail explicitly without silently truncating them',()=>{
  assert.throws(()=>splitCommit({...commit,files:[{filename:'huge.json',patch:'+'+'x'.repeat(20000)}]}),/Tek diff satırı/);
  assert.throws(()=>issueBatches([{identifier:'FMN-huge',description:'x'.repeat(110000)}],[item]),/FMN-huge/);
});

test('dense evidence catalogs adaptively subdivide without recursive overflow',async()=>{
  const filename='x'.repeat(180)+'.cs';
  const patch=Array.from({length:2600},(_,i)=>`+guard${i}();`).join('\n');
  const seen=[];
  const result=await analyze({...commit,files:[{filename,patch}]},[],'http://localhost:11434','test',async(url,options)=>{
    const input=JSON.parse(JSON.parse(options.body).messages[1].content);
    if(input.stage==='consolidate') return reply({groups:[{members:input.work.map(w=>w.id),title:item.title,summary:item.summary}]});
    seen.push(input.commit.files[0].patch);
    return reply({work:[{...item,evidence:[{id:input.evidenceCatalog[0].id}]}]});
  });
  assert.equal(seen.join(''),patch);assert.equal(result.work.length,1);
});
