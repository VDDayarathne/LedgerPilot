import { useState } from 'react'
import { Dialog } from './Dialog'
import { useAsyncTask } from './useAsyncTask'
export function useConfirmation(){
 const [pending,setPending]=useState<{title:string;description:string;action:()=>Promise<void>}>(),task=useAsyncTask()
 return {ask:(title:string,description:string,action:()=>Promise<void>)=>{task.clearError();setPending({title,description,action})},dialog:<Dialog open={!!pending} title={pending?.title??'Confirm action'} onClose={()=>setPending(undefined)} busy={task.busy} size="small"><p>{pending?.description}</p>{task.error&&<div className="notice" role="alert">{task.error}</div>}<div className="dialog-actions"><button type="button" className="secondary" disabled={task.busy} onClick={()=>setPending(undefined)}>Cancel</button><button type="button" disabled={task.busy} onClick={()=>void task.run(async()=>{if(!pending)return;await pending.action();setPending(undefined)})}>{task.busy?'Saving…':'Confirm change'}</button></div></Dialog>}
}
