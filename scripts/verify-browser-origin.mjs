import assert from 'node:assert/strict';
import fs from 'node:fs';
const base = process.env.CARGO_FRONTEND || 'http://127.0.0.1:5173';
const browserOrigin = 'http://127.0.0.1:5173';
const results = [];
async function check(name, method, path, body, status, origin = browserOrigin, verify = () => {}, extraHeaders = {}) {
  const response = await fetch(base+path, {
    method, headers: { Origin:origin, ...(body===undefined?{}:{'Content-Type':'application/json'}), ...extraHeaders },
    ...(body===undefined?{}:{body:JSON.stringify(body)}),
  });
  const text = await response.text();
  let data;
  try { data=JSON.parse(text); } catch { data=text; }
  const item = {name,method,path,origin,...(body===undefined?{}:{input:body}),status:response.status,allowOrigin:response.headers.get('access-control-allow-origin'),response:data};
  results.push(item);
  try {
    assert.equal(response.status,status);
    if(status!==403) assert.equal(item.allowOrigin,origin);
    verify(data);
    item.passed=true;
  } catch(error) { item.passed=false; item.failure=error.message; }
  console.log(`${item.passed?'PASS':'FAIL'} ${name}: HTTP ${item.status}`);
  return data;
}
for(const origin of ['http://localhost:5173',browserOrigin]) {
  await check('POST reaches controller '+origin,'POST','/api/bookings/999999/pickup',undefined,404,origin,d=>assert.equal(d.error,'Booking not found'));
  // Vite handles development-server preflights with HTTP 204 (no content).
  await check('JSON preflight '+origin,'OPTIONS','/api/bookings/999999/extend',undefined,204,origin,()=>{},{'Access-Control-Request-Method':'POST','Access-Control-Request-Headers':'content-type'});
}
await check('unapproved origin stays blocked','POST','/api/bookings/999999/pickup',undefined,403,'http://unapproved.invalid');
await check('create validation no CORS rejection','POST','/api/bookings',{},400);
await check('extend validation no CORS rejection','POST','/api/bookings/8/extend',{extraDays:'7'},400);
await check('return validation no CORS rejection','POST','/api/bookings/6/return',{kmDriven:-1,returnTime:'09:00'},400);
if(results.every(r=>r.passed)) {
  for(const id of [1,3]) {
    const detail=await (await fetch(base+`/api/bookings/${id}`)).json();
    await check('pickup '+id,'POST',`/api/bookings/${id}/pickup`,undefined,detail.booking.status==='BOOKED'?200:409,browserOrigin,d=>{
      if(detail.booking.status==='BOOKED') assert.equal(d.booking.status,'ON_TRIP');
      else assert.equal(detail.booking.status,'ON_TRIP');
    });
  }
  const eighth=await (await fetch(base+'/api/bookings/8')).json();
  if(eighth.booking.endDate==='2026-12-23' && eighth.booking.extensionCount===0) {
    await check('extend 8 seven days','POST','/api/bookings/8/extend',{extraDays:7},200,browserOrigin,d=>{assert.equal(d.fee,4600000);assert.equal(d.booking.endDate,'2026-12-30');assert.equal(d.history.length,1);});
  }
  await check('extension persisted independently','GET','/api/bookings/8',undefined,200,browserOrigin,d=>{assert.equal(d.booking.endDate,'2026-12-30');assert.equal(d.booking.extensionFee,4600000);assert.equal(d.history.length,1);});
  const sixth=await (await fetch(base+'/api/bookings/6')).json();
  if(sixth.booking.status==='ON_TRIP') {
    await check('return 6 exact bill','POST','/api/bookings/6/return',{kmDriven:1029,returnTime:'09:00'},200,browserOrigin,d=>{assert.equal(d.booking.status,'RETURNED');assert.equal(d.booking.lateFee,1500000);assert.equal(d.booking.extraKmFee,116000);assert.equal(d.booking.serviceFee,224000);assert.equal(d.booking.totalAmount,5840000);});
  }
  await check('return persisted independently','GET','/api/bookings/6',undefined,200,browserOrigin,d=>{assert.equal(d.booking.status,'RETURNED');assert.equal(d.booking.totalAmount,5840000);});
  const list=await (await fetch(base+'/api/bookings?size=50')).json();
  if(!list.bookings.some(b=>b.customerName==='QA browser origin')) {
    await check('create with browser origin','POST','/api/bookings',{carId:1,customerName:'QA browser origin',startDate:'2027-02-15',endDate:'2027-02-16'},201,browserOrigin,d=>{assert.equal(d.booking.status,'BOOKED');assert.equal(d.booking.rentalFee,1400000);});
  }
  await check('November report unaffected','GET','/api/reports/monthly?month=2026-11',undefined,200,browserOrigin,d=>{assert.equal(d.totalBookings,4);assert.equal(d.totalRevenue,19916000);});
}
fs.writeFileSync(new URL('../evidence/browser-origin.json',import.meta.url),JSON.stringify({at:new Date().toISOString(),base,results},null,2));
if(results.some(r=>!r.passed)) process.exitCode=1;
