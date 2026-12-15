// Advisory UI mirror. Backend validation always decides whether a claim can be submitted.
export function compareDecimal(a,b){
 const units=s=>{if(!/^-?(?:0|[1-9][0-9]{0,14})(?:\.[0-9]{1,4})?$/.test(s))throw Error('Invalid decimal');const negative=s.startsWith('-');const [whole,fraction='']=s.replace(/^-/,'').split('.');return BigInt(whole+fraction.padEnd(4,'0'))*(negative?-1n:1n)}
 const x=units(a),y=units(b);return x<y?-1:x>y?1:0
}
export function matchesConditions(group,context){
 if(!group)return true
 const results=group.conditions.map(c=>{const actual=context[c.fact];if(actual==null)return c.operator==='NE';let n;try{n=c.fact==='total'?compareDecimal(actual,c.value):actual<c.value?-1:actual>c.value?1:0}catch{return false}return ({EQ:n===0,NE:n!==0,GT:n>0,GTE:n>=0,LT:n<0,LTE:n<=0})[c.operator]??false})
 return group.mode==='ALL'?results.every(Boolean):results.some(Boolean)
}
export function fieldState(field,context){const visible=matchesConditions(field.visibleWhen,context);return {visible,required:visible&&(field.required||!!field.requiredWhen&&matchesConditions(field.requiredWhen,context))}}

export function adoptValues(form,prior={}){return Object.fromEntries((form?.definition.fields??[]).flatMap(f=>prior[f.key]!==undefined?[[f.key,prior[f.key]]]:f.type==='CHECKBOX'?[[f.key,'false']]:[]))}
