import test from 'node:test';
import assert from 'node:assert/strict';
import { authorFor, validatePlan, applyPlan, collectCommits, clients, analyze } from './sync.mjs';
const commit={sha:'a'.repeat(40),author:null,commit:{message:'Fixes FMN-10; additional shipping guard',author:{name:'ibrahim',date:'2026-09-08T10:00:00Z'}},files:[{filename:'main.cs',patch:'@@ -1 +1 @@\n-oldHandler();\n+newHandler();\n+extraGuard();'}]};
const existing=[{id:'old',identifier:'FMN-10',title:'Original task',url:'old'}];
const person={id:'person',name:'ibrahim malgir',active:true};
const item={title:'Ek kontrol ekle',summary:'Ek kontrol uygulandı.',status:'completed',confidence:0.98,existingIdentifier:null,evidence:[{path:'main.cs',quote:'+extraGuard();'}]};
function apiFixture() {
  const writes=[];
  return {writes,api:{linear:async (query,args)=>{
    if(query.startsWith('mutation')) {writes.push(args.input);return {issueCreate:{success:true,issue:{...args.input,identifier:'FMN-14',url:'https://linear.app/fmnaship/issue/FMN-14'}}};}
    return {issue:{id:args.id,url:'https://linear.app/fmnaship/issue/FMN-14',assignee:{id:'person'},state:{id:'done'}}};
  }}};
}
test('existing task and extra work in SAME commit: only extra item becomes new Done task',async()=>{
  const f=apiFixture();const plan={work:[{...item,title:'Mevcut iş',existingIdentifier:'FMN-10',evidence:[{path:'main.cs',quote:'+newHandler();'}]},item]};
  validatePlan(plan,commit,existing);
  const result=await applyPlan({plan,commit,repo:'FmnaShip/backend',person,doneId:'done',issues:[...existing],api:f.api});
  assert.deepEqual(result.map(r=>r.status),['matched','created']);assert.equal(f.writes.length,1);assert.equal(f.writes[0].assigneeId,'person');assert.equal(f.writes[0].stateId,'done');
});
test('hallucinated evidence, unknown issue IDs and invented paths are rejected',()=>{
  for(const change of [{existingIdentifier:'FMN-999'},{evidence:[{path:'not-present.cs',quote:'+extraGuard();'}]},{evidence:[{path:'main.cs',quote:'+invented();'}]}])assert.throws(()=>validatePlan({work:[{...item,...change}]},commit,existing));
});
test('uncertain, incomplete and low confidence items never become Done',async()=>{
  const f=apiFixture();
  for(const change of [{status:'uncertain'},{status:'in_progress'},{confidence:0.89}]){
    const result=await applyPlan({plan:{work:[{...item,...change}]},commit,repo:'FmnaShip/backend',person,doneId:'done',issues:[],api:f.api});
    assert.equal(result[0].status,'review_required');
  }assert.equal(f.writes.length,0);
});
test('non-work is ignored without falsely failing the import',async()=>{
  const f=apiFixture();const result=await applyPlan({plan:{work:[{...item,status:'non_work'}]},commit,repo:'FmnaShip/backend',person,doneId:'done',issues:[],api:f.api});
  assert.equal(result[0].status,'ignored');assert.equal(f.writes.length,0);
});
test('rerun uses source/evidence identity even if title wording changes',async()=>{
  const f=apiFixture();const issues=[];const args={commit,repo:'FmnaShip/backend',person,doneId:'done',issues,api:f.api};
  await applyPlan({...args,plan:{work:[item]}});
  const result=await applyPlan({...args,plan:{work:[{...item,title:'Farklı başlık'}]}});
  assert.equal(result[0].status,'already_imported');assert.equal(f.writes.length,1);
});
test('dry run never writes to Linear',async()=>{
  const f=apiFixture();const result=await applyPlan({plan:{work:[item]},commit,repo:'FmnaShip/backend',person,doneId:'done',issues:[],api:f.api,dryRun:true});
  assert.equal(result[0].status,'would_create');assert.equal(f.writes.length,0);
});
test('a user-linked author cannot be matched via an unverified same-name alias',()=>{
  const map=[{name:'ibrahim',linearName:'ibrahim malgir'}];
  assert.equal(authorFor(commit,[person],map).id,'person');
  assert.throws(()=>authorFor({...commit,author:{login:'other'}},[person],map));
  assert.equal(authorFor({...commit,author:{type:'Bot'}},[person],map),null);
});
test('compare pagination retrieves all commits and rejects an implicit history import',async()=>{
  let calls=0;const api={gh:async()=>({total_commits:3,commits:[{sha:String(++calls)}]})};
  const result=await collectCommits(api,'FmnaShip/backend','a'.repeat(40),'b'.repeat(40));
  assert.equal(result.length,3);assert.equal(calls,3);
  await assert.rejects(collectCommits(api,'FmnaShip/backend','0'.repeat(40),'b'.repeat(40)));
});
test('HTTP 200 GraphQL errors do not masquerade as success',async()=>{
  const api=clients({},async()=>({ok:true,json:async()=>({errors:[{}],data:{}})}));
  await assert.rejects(api.linear('query{}'));
});
test('verification catches a task assigned to the wrong user',async()=>{
  const f=apiFixture();const original=f.api.linear;
  f.api.linear=async(q,v)=>q.startsWith('mutation')?original(q,v):{issue:{assignee:{id:'wrong'},state:{id:'done'}}};
  await assert.rejects(applyPlan({plan:{work:[item]},commit,repo:'FmnaShip/backend',person,doneId:'done',issues:[],api:f.api}),/doğrulanamadı/);
});

test('invalid evidence is corrected against the original diff', async()=>{
  const bad={work:[{...item,evidence:[{path:'main.cs',quote:'+fabricatedGuard();'}]}]};
  const good={work:[item]}; const requests=[];
  const fetcher=async(url,options)=>{requests.push(JSON.parse(options.body));return {ok:true,json:async()=>({message:{content:JSON.stringify(requests.length===1?bad:good)}})};};
  assert.deepEqual(await analyze(commit,existing,'http://127.0.0.1:11434','test',fetcher),good);
  assert.equal(requests.length,2);
  assert.equal(requests[0].messages[1].content,requests[1].messages[1].content);
  assert.ok(requests[1].messages.at(-1).content.includes('work[0].evidence[0]'));
});
test('fabricated evidence fails after three attempts', async()=>{
  let calls=0;
  const fetcher=async()=>{calls++;return {ok:true,json:async()=>({message:{content:JSON.stringify({work:[{...item,evidence:[{path:'main.cs',quote:'+fabricatedGuard();'}]}]})}})};};
  await assert.rejects(analyze(commit,existing,'http://127.0.0.1:11434','test',fetcher),/Kod kanıtı/);
  assert.equal(calls,3);
});
test('missing patches and unknown issue IDs are not bypassed by retries', async()=>{
  let calls=0;
  const fetcher=async()=>{calls++;return {ok:true,json:async()=>({message:{content:JSON.stringify({work:[{...item,existingIdentifier:'FMN-999'}]})}})};};
  await assert.rejects(analyze({...commit,files:[{filename:'image.png'}]},existing,'http://127.0.0.1:11434','test',fetcher),/diff içeriği eksik/);
  assert.equal(calls,0);
  await assert.rejects(analyze(commit,existing,'http://127.0.0.1:11434','test',fetcher),/bilinmeyen Linear/);
  assert.equal(calls,1);
});
