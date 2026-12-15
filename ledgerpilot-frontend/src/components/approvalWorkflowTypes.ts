import type { RuleGroup } from './DynamicExpenseFields'
export type Person={userId:string;name:string;role:string}
export type WorkflowStage={name:string;role:string|null;userIds:string[];requiredVotes:number;voting?:'ANY'|'ALL'|'QUORUM';conditions?:RuleGroup|null}
export type WorkflowSpec={name:string;priority:number;currency:string;minimum:string;maximum:string|null;categoryId:string|null;departmentId:string|null;validFrom:string|null;validUntil:string|null;allowDelegation:boolean;reminderHours:number;maxReminders:number;stages:WorkflowStage[];conditions?:RuleGroup|null}
export type WorkflowPolicy={id:string;familyId:string;revision:number;active:boolean;version:number;definition:WorkflowSpec}
export type WorkflowPreviewData={ready:boolean;code:string;message:string;policyId:string|null;revision:number|null;policy:WorkflowSpec|null;execution:WorkflowSpec|null;matches:{id:string;revision:number;name:string;priority:number;matches:boolean;reasons:string[]}[];stages:{sourceStage:number;executionStage:number|null;name:string;included:boolean;voting:string;requiredVotes:number;approvers:Person[];explanation:string}[];evaluatedOn:string;submitterId:string}
