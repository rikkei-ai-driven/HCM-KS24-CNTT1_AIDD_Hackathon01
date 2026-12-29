import fs from 'node:fs';
const root = new URL('../',import.meta.url);
const read = p => fs.readFileSync(new URL(p,root),'utf8');
let submission = read('submission.md');
function summarize(data) {
  if (data.error) return data.error;
  if (data.bookings) return JSON.stringify({ ids:data.bookings.map(b=>b.id),page:data.page,totalItems:data.totalItems,totalPages:data.totalPages });
  if (data.booking) {
    const b = data.booking;
    const summary = { id:b.id,status:b.status,endDate:b.endDate,extensionCount:b.extensionCount,extensionFee:b.extensionFee,lateFee:b.lateFee,extraKmFee:b.extraKmFee,serviceFee:b.serviceFee,totalAmount:b.totalAmount };
    if (data.fee!==undefined) summary.fee=data.fee;
    if (data.history) summary.historyRows=data.history.length;
    return JSON.stringify(summary);
  }
  return JSON.stringify(data);
}
function section(number,next,files,note) {
  const start = submission.indexOf(`## ${number}.`);
  const end = submission.indexOf(`## ${next}.`,start);
  if(start<0 || end<0) throw new Error('Missing submission section');
  const title = submission.slice(start,submission.indexOf('\n',start));
  let rows = '';
  let count = 0;
  for(const file of files) {
    const data = JSON.parse(read(`evidence/${file}`));
    for(const result of data.results) {
      count++;
      const input = result.input === undefined ? '' : `; body=${JSON.stringify(result.input)}`;
      const outcome = summarize(result.response);
      rows += `| ${result.name.replaceAll('|','/')} | \`${result.method} ${result.path}${input}\` | ${result.status} | ${result.passed?'PASS':'FAIL'}; ${String(outcome).replaceAll('|','/')} |\n`;
    }
  }
  const block = `${title}\n\n${note}\n\nLệnh: ${files.map(f=>'`node scripts/verify-api.mjs '+f.match(/\d+/)[0]+'`').join(', ')}. Kết quả chi tiết giữ nguyên trong ${files.map(f=>'`evidence/'+f+'`').join(', ')} (${count} ca).\n\n| Ca kiểm | Đầu vào | HTTP | Kết quả thực tế |\n|---|---|---|---|\n${rows}\n---\n\n`;
  submission = submission.slice(0,start)+block+submission.slice(end);
}
section(2,3,['api-stage-1.json'],'Người điều phối tự gọi HTTP tới Spring Boot kết nối MySQL thật, seed gốc 22 đơn. Kiểm tra trước các thao tác thay đổi dữ liệu.');
section(3,4,['api-stage-2.json'],'Chạy tiếp trên dữ liệu bước1; kiểm lỗi không làm đổi đơn, phí 1/2/7 ngày và đọc lịch sử độc lập.');
section(4,5,['api-stage-3.json','api-stage-4.json'],'Chạy tiếp sau gia hạn. Khởi động lại backend giữa stage3 và stage4 để đọc lại lịch sử MySQL. Stage4 tạo hai đơn kiểm tra 18:00 và 18:01 bằng API, không sửa dữ liệu seed bằng SQL.');
fs.writeFileSync(new URL('submission.md',root),submission);
console.log('Updated submission from independently captured HTTP responses.');
