import http from 'k6/http';
import {check,fail} from 'k6';
const base=__ENV.API||'http://127.0.0.1:8080/api';
const rate=Number(__ENV.RATE||100);
export const options={scenarios:{list:{executor:'constant-arrival-rate',duration:'15s',rate,timeUnit:'1s',preAllocatedVUs:50,maxVUs:160}},summaryTrendStats:['avg','med','p(95)','p(99)','max']};
export function setup(){
 const token=http.get(base+'/token').json('token');
 const login=http.post(base+'/login',{username:'admin',password:__ENV.DEMO_PASSWORD,_csrf:token});
 if(login.status!==204)fail('Login failed');
 return http.cookieJar().cookiesForURL(base+'/transactions').JSESSIONID[0];
}
export default function(session){
 const response=http.get(base+'/transactions?size=20',{cookies:{JSESSIONID:session}});
 check(response,{'authorized list':r=>r.status===200 && r.body.startsWith('[')});
}
export function handleSummary(data){
 const metrics={};
 for(const k of ['http_req_duration','http_req_failed','http_reqs','checks','dropped_iterations','iterations']) metrics[k]=data.metrics[k]?.values;
 return {['benchmarks/'+rate+'.json']:JSON.stringify(metrics,null,2)};
}
