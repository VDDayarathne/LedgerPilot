import { useRef, useState } from 'react'
import { errorMessage } from '../../api/client'
/** A synchronous lock prevents two submissions before React paints the disabled button. */
export function useAsyncTask(){
 const lock=useRef(false),[busy,setBusy]=useState(false),[error,setError]=useState('')
 const run=async(task:()=>Promise<void>)=>{if(lock.current)return;lock.current=true;setBusy(true);setError('');try{await task()}catch(e){setError(errorMessage(e))}finally{lock.current=false;setBusy(false)}}
 return {busy,error,run,clearError:()=>setError('')}
}
