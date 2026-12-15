import type { CustomField, RuleGroup, RuleContext, FormDefinition } from './DynamicExpenseFields'
export function compareDecimal(a:string,b:string):number
export function matchesConditions(group:RuleGroup|null,context:RuleContext):boolean
export function fieldState(field:CustomField,context:RuleContext):{visible:boolean;required:boolean}

export function adoptValues(form:{definition:FormDefinition}|null,prior?:Record<string,string>):Record<string,string>
