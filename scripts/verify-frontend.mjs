import assert from 'node:assert/strict';
import fs from 'node:fs';
const base = process.env.CARGO_FRONTEND || 'http://127.0.0.1:5173';
const results = [];
for (const path of ['/', '/src/App.jsx', '/src/styles.css', '/api/health', '/api/bookings?page=1&size=5', '/api/bookings/8', '/api/reports/monthly?month=2026-11']) {
  const response = await fetch(base+path);
  const content = await response.text();
  assert.equal(response.status,200,path);
  let summary = {bytes:Buffer.byteLength(content)};
  if(path.startsWith('/api/')) {
    const data = JSON.parse(content);
    if(path==='/api/health') assert.equal(data.today,'2026-12-18');
    if(path.startsWith('/api/bookings?')) assert.deepEqual(data.bookings.map(b=>b.id),[1,2,3,4,5]);
    if(path.includes('/reports/')) assert.equal(data.totalRevenue,19916000);
    summary = data.bookings ? {ids:data.bookings.map(b=>b.id),totalItems:data.totalItems} : data;
  }
  results.push({path,status:response.status,passed:true,summary});
  console.log('PASS frontend/proxy '+path);
}
fs.writeFileSync(new URL('../evidence/frontend-proxy.json',import.meta.url),JSON.stringify({at:new Date().toISOString(),base,results,browserUI:'Not verified: native pipe and browser host unavailable'},null,2));
