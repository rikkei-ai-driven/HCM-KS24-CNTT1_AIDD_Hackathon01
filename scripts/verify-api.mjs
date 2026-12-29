import assert from 'node:assert/strict';
import fs from 'node:fs';

// Run against an isolated database seeded from the unchanged init.sql.
// Stages mutate bookings; run each stage once, in order, on that seed.
const stage = process.argv[2] || '1';
const base = process.env.CARGO_API || 'http://localhost:8080';
const results = [];
async function check(name, method, path, body, status, verify = () => {}) {
  const response = await fetch(base + path, {
    method,
    ...(body === undefined ? {} : { headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }),
  });
  const data = await response.json();
  const item = { name, method, path, ...(body === undefined ? {} : { input: body }), status: response.status, response: data };
  results.push(item);
  try {
    assert.equal(response.status, status);
    if (status >= 400) assert.equal(typeof data.error, 'string');
    verify(data);
    item.passed = true;
  } catch (error) {
    item.passed = false;
    item.failure = error.message;
  }
  console.log(`${item.passed ? 'PASS' : 'FAIL'} ${name}: HTTP ${response.status}`);
}
if (stage === '1') {
  await check('health fixed today', 'GET', '/api/health', undefined, 200, d => assert.equal(d.today, '2026-12-18'));
  await check('first page', 'GET', '/api/bookings?page=1&size=5', undefined, 200, d => { assert.deepEqual(d.bookings.map(b => b.id), [1,2,3,4,5]); assert.equal(d.totalItems,22); });
  await check('last page', 'GET', '/api/bookings?page=5&size=5', undefined, 200, d => assert.deepEqual(d.bookings.map(b => b.id), [21,22]));
  for (const query of ['page=0','page=1.5','page=','size=0','size=51','size=1.5','size=abc','carType=VAN']) {
    await check(`invalid ${query}`, 'GET', '/api/bookings?' + query, undefined, 400);
  }
  for (const page of ['9999','999999999999999999999999999999999999999999']) {
    await check(`empty page ${page}`, 'GET', `/api/bookings?page=${page}&size=5`, undefined, 200, d => assert.deepEqual(d.bookings, []));
  }
  await check('combined filter', 'GET', '/api/bookings?status=BOOKED&carType=SEDAN&page=1&size=5', undefined, 200, d => { assert.deepEqual(d.bookings.map(b => b.id),[1,2,3,12]); assert.equal(d.totalItems,4); assert.equal(d.totalPages,1); });
  for (const [id,status] of [[2,409],[10,409],[6,409],[999999,404],[1,200],[3,200],[1,409]]) {
    await check(`pickup ${id} expects ${status}`, 'POST', `/api/bookings/${id}/pickup`, undefined, status, d => { if(status===200) assert.equal(d.booking.status,'ON_TRIP'); });
  }
}
if (stage === '2') {
  for (const body of [{},{extraDays:null},{extraDays:0},{extraDays:11},{extraDays:2.5},{extraDays:'3'},{extraDays:true}]) {
    await check('invalid extraDays '+JSON.stringify(body),'POST','/api/bookings/8/extend',body,400);
  }
  for (const [id,body,status] of [[999999,{extraDays:1},404],[9,{extraDays:1},409],[6,{extraDays:1},409],[11,{extraDays:1},409],[15,{extraDays:1},409],[4,{extraDays:2},409]]) {
    await check(`extension rejected ${id}`,'POST',`/api/bookings/${id}/extend`,body,status);
  }
  await check('failed extension unchanged','GET','/api/bookings/4',undefined,200,d=>{assert.equal(d.booking.endDate,'2026-12-18');assert.equal(d.booking.extensionCount,0);assert.equal(d.history.length,0);});
  await check('extension 7 days','POST','/api/bookings/8/extend',{extraDays:7},200,d=>{assert.equal(d.fee,4600000);assert.equal(d.booking.endDate,'2026-12-30');assert.equal(d.history.length,1);assert.equal(d.booking.rentalFee,3200000);});
  await check('extension 1 day','POST','/api/bookings/4/extend',{extraDays:1},200,d=>{assert.equal(d.fee,1200000);assert.equal(d.booking.endDate,'2026-12-19');});
  await check('extension 2 days cancelled booking ignored','POST','/api/bookings/14/extend',{extraDays:2},200,d=>{assert.equal(d.fee,2600000);assert.equal(d.booking.endDate,'2026-12-25');});
  await check('history read independently','GET','/api/bookings/8',undefined,200,d=>{assert.equal(d.history.length,1);assert.equal(d.history[0].fee,4600000);});
}
if (stage === '3') {
  for (const body of [{},{kmDriven:-1,returnTime:'09:00'},{kmDriven:1.5,returnTime:'09:00'},{kmDriven:'3',returnTime:'09:00'},{kmDriven:true,returnTime:'09:00'},{kmDriven:0,returnTime:'24:00'},{kmDriven:0,returnTime:'9:00'},{kmDriven:0,returnTime:null}]) {
    await check('invalid return '+JSON.stringify(body),'POST','/api/bookings/6/return',body,400);
  }
  await check('return BOOKED rejected','POST','/api/bookings/2/return',{kmDriven:0,returnTime:'09:00'},409);
  await check('return missing rejected','POST','/api/bookings/999999/return',{kmDriven:0,returnTime:'09:00'},404);
  await check('late and excess km exact fee','POST','/api/bookings/6/return',{kmDriven:1029,returnTime:'09:00'},200,d=>{for(const [k,v] of Object.entries({lateFee:1500000,extraKmFee:116000,serviceFee:224000,totalAmount:5840000,returnedDate:'2026-12-18',status:'RETURNED'}))assert.equal(d.booking[k],v);});
  for (const operation of ['pickup','extend','return']) await check('returned blocks '+operation,'POST',`/api/bookings/6/${operation}`,operation==='extend'?{extraDays:1}:{kmDriven:0,returnTime:'09:00'},409);
  await check('early return includes extension fee','POST','/api/bookings/4/return',{kmDriven:0,returnTime:'19:00'},200,d=>{assert.equal(d.booking.lateFee,0);assert.equal(d.booking.extensionFee,1200000);assert.equal(d.booking.totalAmount,6240000);});
  for (const month of ['', '2026-13','11-2026','2026-1']) await check('invalid month '+month,'GET','/api/reports/monthly?month='+month,undefined,400);
  await check('missing month','GET','/api/reports/monthly',undefined,400);
  await check('November report','GET','/api/reports/monthly?month=2026-11',undefined,200,d=>{assert.equal(d.totalBookings,4);assert.equal(d.totalRevenue,19916000);assert.deepEqual(Object.fromEntries(d.byCarType.map(g=>[g.carType,[g.count,g.revenue]])),{SEDAN:[2,6812000],SUV:[1,10608000],MPV:[1,2496000]});});
  await check('December uses returned date including November end date','GET','/api/reports/monthly?month=2026-12',undefined,200,d=>{assert.equal(d.totalBookings,5);assert.equal(d.totalRevenue,29448000);assert.deepEqual(Object.fromEntries(d.byCarType.map(g=>[g.carType,[g.count,g.revenue]])),{SEDAN:[1,3900000],SUV:[3,16968000],MPV:[1,8580000]});});
  await check('empty month all types','GET','/api/reports/monthly?month=2027-01',undefined,200,d=>{assert.equal(d.totalBookings,0);assert.equal(d.totalRevenue,0);assert.equal(d.byCarType.length,3);for(const group of d.byCarType){assert.equal(group.count,0);assert.equal(group.revenue,0);}});
}
if (stage === '4') {
  const detail = await (await fetch(base+'/api/bookings/6')).json();
  const health = await (await fetch(base+'/api/health')).json();
  const car = detail.booking.car;
  for (const returnTime of ['18:00','18:01']) {
    let id;
    await check('create boundary booking '+returnTime,'POST','/api/bookings',{carId:car.id,customerName:'QA return '+returnTime,startDate:health.today,endDate:health.today},201,d=>{id=d.booking.id;assert.equal(d.booking.rentalFee,car.dailyRate);});
    if (!id) continue;
    await check('pickup boundary booking '+returnTime,'POST',`/api/bookings/${id}/pickup`,undefined,200);
    await check('return boundary '+returnTime,'POST',`/api/bookings/${id}/return`,{kmDriven:0,returnTime},200,d=>{const late=returnTime==='18:00'?0:Math.floor(car.dailyRate*1.5);const subtotal=car.dailyRate+late;assert.equal(d.booking.lateFee,late);assert.equal(d.booking.totalAmount,subtotal+Math.floor(subtotal*4/100000)*1000);});
  }
  await check('create adjacent existing booking rejected','POST','/api/bookings',{carId:car.id,customerName:'QA cleaning conflict',startDate:'2026-12-19',endDate:'2026-12-19'},409);
  await check('create past date rejected','POST','/api/bookings',{carId:car.id,customerName:'QA invalid date',startDate:'2026-12-17',endDate:'2026-12-17'},400);
  await check('create missing name rejected','POST','/api/bookings',{carId:car.id,customerName:'',startDate:'2027-02-01',endDate:'2027-02-01'},400);
  await check('history persists after backend restart','GET','/api/bookings/8',undefined,200,d=>{assert.equal(d.history.length,1);assert.equal(d.history[0].fee,4600000);});
}
fs.mkdirSync(new URL('../evidence/',import.meta.url),{recursive:true});
fs.writeFileSync(new URL(`../evidence/api-stage-${stage}.json`,import.meta.url),JSON.stringify({at:new Date().toISOString(),base,stage,results},null,2));
if(results.some(r=>!r.passed)) process.exitCode=1;
