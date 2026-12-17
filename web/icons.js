const paths={
home:'M3 10 12 3l9 7v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1Z',
calendar:'M5 5h14q2 0 2 2v12q0 2-2 2H5q-2 0-2-2V7q0-2 2-2Zm-2 5h18M8 3v4m8-4v4M8 15h1m3 0h1m3 0h.2',
progress:'M4 20V10m8 10V4m8 16v-6',
settings:'M10 2h4l.6 2.4 2 .9L19 4l2 3-1.5 2 .6 2 2 1v3l-2.5.5-1.1 2L19 20l-3 1.6-2-1.6h-4l-2 1.6L5 20l.5-2.5-1.1-2L2 15v-3l2-1 .6-2L3 7l2-3 2.4 1.3 2-.9Z M15.5 12a3.5 3.5 0 1 1-7 0 3.5 3.5 0 0 1 7 0',
plus:'M5 12h14M12 5v14', close:'M6 6l12 12M6 18 18 6',
prev:'m15 6-6 6 6 6',next:'m9 6 6 6-6 6',arrow:'M4 12h16m-6-6 6 6-6 6',
up:'M5 19 19 5M6 5h13v13', check:'m5 12 4 4 10-10',
target:'M21 12a9 9 0 1 1-9-9m5 9a5 5 0 1 1-5-5m0 5 8-8m-4 4 .5-4L20 2v2h2l-2 3.5Z',
pin:'M20 10q0 5-8 12Q4 15 4 10a8 8 0 1 1 16 0M15 10a3 3 0 1 1-6 0 3 3 0 0 1 6 0',
clock:'M21.5 12a9.5 9.5 0 1 1-19 0 9.5 9.5 0 1 1 19 0M12 6v6l4 2',
fire:'M13 2c1 7-5 6-4 12-2-1-3-3-3-4-5 8 2 12 6 12 7 0 10-7 6-13q0 3-2 4 2-7-3-11Z',
gym:'M3 9v6m3-9v12m12-12v12m3-9v6M6 12h12M1 12h2m18 0h2',
bolt:'M14 2 4 14h7l-1 8 10-12h-7Z',
share:'M12 16V2m-5 5 5-5 5 5M5 11H3v10h18V11h-2',
locate:'M20 12a8 8 0 1 1-16 0 8 8 0 1 1 16 0M12 1v4m0 14v4M1 12h4m14 0h4M14 12a2 2 0 1 1-4 0 2 2 0 1 1 4 0',
trophy:'M6 3h12v6a6 6 0 0 1-12 0ZM6 5H2q0 7 5 7m11-7h4q0 7-5 7m-5 3v6m-5 0h10',
download:'M12 3v12m-5-5 5 5 5-5M5 17v2a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-2',
upload:'M12 15V3m-5 5 5-5 5 5M5 17v2a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-2',
undo:'M9 14 4 9l5-5M4 9h10.5a5.5 5.5 0 0 1 0 11H11',
trash:'M4 7h16m-10 4v6m4-6v6M6 7l1 12a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2l1-12M9 7V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v3'
}
export const icon=(name,size=20)=>`<svg aria-hidden="true" width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="${name==='gym'||name==='progress'?2.6:1.9}" stroke-linecap="round" stroke-linejoin="round"><path d="${paths[name]}"/></svg>`
export const logo=`<span class="logo"><img src="media/mark.svg" width="34" height="30" alt="">Tempo</span>`
export const rings=`<svg class="rings" viewBox="0 0 300 240" fill="none" aria-hidden="true">${Array.from({length:17},(_,i)=>`<ellipse cx="${107+i*6}" cy="${140-i*3}" rx="98" ry="54" transform="rotate(${i*5-75} ${107+i*6} ${140-i*3})" stroke="currentColor" stroke-width="3.5"/>`).join('')}</svg>`
