import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'

const source = await readFile(new URL('../../src/router/visibility.ts', import.meta.url),'utf8')
const code = ts.transpileModule(source,{compilerOptions:{module:ts.ModuleKind.ESNext,target:ts.ScriptTarget.ES2022}}).outputText
const {canOpenStudentLeave,canOpenLeaveApproval,canOpenPeoplePage,visibleAchievementLinks}=await import('data:text/javascript;base64,'+Buffer.from(code).toString('base64'))
const ctx=(isStudent,perms)=>({isStudent,hasPerm:perm=>perms.includes(perm)})
const teacher=ctx(false,['leave:apply','leave:approve','system:teacher:list','system:student:list','apartment:list'])
assert.equal(canOpenStudentLeave(teacher),false,'teacher must never see student-only leave action')
assert.equal(canOpenLeaveApproval(teacher),true)
const student=ctx(true,['leave:apply','leave:approve','system:student:list','system:teacher:list','apartment:list'])
assert.equal(canOpenStudentLeave(student),true)
assert.equal(canOpenLeaveApproval(student),false)
assert.equal(canOpenPeoplePage(student,'teacher'),false)
assert.equal(canOpenPeoplePage(student,'apartment'),false)
assert.equal(canOpenPeoplePage(student,'student'),true)
const noPerm=ctx(false,[])
for(const page of ['student','teacher','apartment'])assert.equal(canOpenPeoplePage(noPerm,page),false)
assert.equal(canOpenStudentLeave(noPerm),false)
assert.equal(canOpenLeaveApproval(noPerm),false)
assert.equal(canOpenPeoplePage(teacher,'teacher'),true)
const teacherLinks=visibleAchievementLinks(ctx(false,['assess:result:list','award:item:list','award:my:list','aid:fund:list']))
assert.deepEqual(teacherLinks.map(x=>x.key),['assess','award','aid'],'teacher must not see student-only achievement links even when stale/overlapping permissions exist')
const studentLinks=visibleAchievementLinks(ctx(true,['assess:result:list','award:item:list','award:my:list','aid:fund:list']))
assert.deepEqual(studentLinks.map(x=>x.key),['my-assess','my-award','aid'],'student must not see teacher-only achievement links')
assert.deepEqual(visibleAchievementLinks(noPerm),[],'no achievement permission means no links')
console.log('Role-aware action and achievement visibility PASS')
