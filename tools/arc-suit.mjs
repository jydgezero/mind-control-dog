// Authoring tool for the wearable model, Commander and exhibits.
// Run with Node.js 22+ from the repository root. No external textures or dependencies.
import { writeFileSync } from 'node:fs';
import { deflateSync, crc32 } from 'node:zlib';
const assets = new URL('../src/main/resources/assets/mindcontroldog/', import.meta.url);
function png(name, size, sample) {
    const word = n => { const b = Buffer.alloc(4); b.writeUInt32BE(n); return b; };
    function chunk(id,data) {
        const bytes = Buffer.concat([Buffer.from(id),data]);
        return Buffer.concat([word(data.length),bytes,word(crc32(bytes))]);
    }
    const raw = Buffer.alloc(size*(4*size+1));
    for (let y=0; y<size; y++) for (let x=0; x<size; x++) {
        const rgb = sample(x,y);
        if (rgb) raw.set([...rgb,255],y*(size*4+1)+1+4*x);
    }
    writeFileSync(new URL('textures/entity/'+name+'.png',assets),Buffer.concat([
        Buffer.from('89504e470d0a1a0a','hex'),
        chunk('IHDR',Buffer.concat([word(size),word(size),Buffer.from([8,6,0,0,0])])),
        chunk('IDAT',deflateSync(raw,{level:9})),chunk('IEND',Buffer.alloc(0))
    ]));
}
// The atlas contains brushed red alloy, satin gold, graphite, chrome and light tiles.
// Highlights are deliberately stepped so the surfaces read at Minecraft's pixel scale.
const palette = [
    '0a0c16','151723','292937','383746','464455','6d7080','a0a7b4','e0ebf6',
    '180e1c','28101f','380e20','4b1023','601027','73132c','8f1430','ac1e3c',
    'c33350','e54463','f36469','ffa291','351525','4d1a31','641b34','872242',
    '3b2221','62422d','916134','b88643','d8a64e','ebc477','f7da9b','fff4ca',
    '40342b','675237','89714d','ae925e','c5ad7b','e1cd99','f5e3b1','fff2d6',
    '231a2d','403243','514352','816577','b58387','f9c1a6','4d1328','73162b',
    '0a202a','134653','216573','408089','7fc3ca','c0edee','101820','26303a',
    '006471','0597a0','12cfd2','43fff1','9fffee','d5fff7','f4fffe','ffffff'
].map(c=>[...Buffer.from(c,'hex')]);
function tile(t,u,v,off=false) {
    if(t>=56) return palette[off?([0,0,1,1,2,2,3,3][t-56]):t];
    if(t<3 || t>=48) return palette[t];
    let refl = 1-.23*v/15+.085*(u-7)/8;
    const k = v+Math.floor(u*.24);
    if(k===4 || k===5) refl+=.055;
    if(k===3) refl+=.11;
    if(k===13 || k===14) refl-=.065;
    if(v===0) refl+=.10;
    if(v===15) refl-=.095;
    if(u===15) refl+=.045;
    if((u*9+v*7+t)%19===0) refl+=.023;
    const metal=t>=10&&t<17;
    const spec=metal ? (.054+Math.max(0,t-11)*.042)*
        (.57*Math.exp(-((k-4)**2/13))+.73*Math.exp(-((u-11)**2/12)-((v-7)**2/81))+
         (u===14?.1:0)) : 0;
    return palette[t].map((x,i)=>Math.max(0,Math.min(255,Math.round(x*refl+spec*[148,116,132][i]))));
}
for(const off of [false,true])png(off?'arc_dark':'arc',128,(x,y)=>tile((y>>4)*8+(x>>4),x%16,y%16,off));
// First-person arm UVs for both hands, including slim sleeves.
png('arc_liner',64,(x,y)=>{
    const left=y>=48;
    let u=x-(left?32:40),v=y-(left?48:16);
    if(u<0||u>=16||v<0||v>=16)return null;
    const side=u>>2;
    u%=4;
    if(left)u=3-u;
    let m=[11,13,15,10,14,13,11,10,1,26,13,15,12,10,14,10][v];
    if(v===8 && (u===1||u===2))m=4;
    if(v>=9&&v<=12){
        if(u===0)m=26;
        if((side===1||side===3)&&u===1)m=[5,6,56,61][v-9];
        if((side===0||side===2)&&u===2)m=[5,60,58,5][v-9];
        if(u===3)m=9;
    }
    if(v===15 && u===1)m=13;
    return tile(m,u*4,v);
});

const bones=[];
let bone, mirror=false, relief=0;
function part(name,x,y) {
    bone={name,x,y,faces:[]};bones.push(bone);
}
function quad(m,a,b,c,d=c){
    // Return the exposed edges of raised trims into the base shell.
    if(relief!==0) {
        const depth=relief;
        relief=0;
        const pts=[a,b,c,d,a], back=pts.map(([x,y,z])=>[x,y,z-depth]);
        quad(m>=56?48:m<9?2:9,back[3],back[2],back[1],back[0]);
        for(let i=0;i<4;i++){
            if(Math.hypot(pts[i][0]-pts[i+1][0],pts[i][1]-pts[i+1][1])>.005)
                quad(m>=56?50:m>=25?25:m<9?2:10,pts[i+1],pts[i],back[i],back[i+1]);
        }
        relief=depth;
    }
    if(mirror)[a,b,c,d]=[d,c,b,a].map(([x,y,z])=>[-x,y,z]);
    const p=[a,b,c,d].flat().map(n=>Math.round(n*1000)/1000);
    if(!p.every(Number.isFinite)||!Number.isInteger(m)||p.length!==12)throw Error('Invalid face '+bone.name);
    const [x,y,z]=[0,1,2].map(i=>p[6+i]-p[i]),[u,v,w]=[0,1,2].map(i=>p[9+i]-p[3+i]);
    if(Math.hypot(y*w-z*v,z*u-x*w,x*v-y*u)<.00001)throw Error('Zero area '+bone.name+' '+p);
    bone.faces.push([m,...p]);
}
function pair(fn){
    for (mirror of [false,true]) fn(mirror?-1:1);
    mirror=false;
}
function band(m,top,bottom){
    for(let j=0;j<top.length-1;j++)quad(Array.isArray(m)?m[j]:m,top[j],bottom[j],bottom[j+1],top[j+1]);
}
const front=(m,x1,x2,y1,y2,z)=>quad(m,[x1,y2,z],[x1,y1,z],[x2,y1,z],[x2,y2,z]);
function seam(m,a,b,w,dx=0){
    const [x,y,z]=a,[X,Y,Z]=b;
    const h=Math.hypot(X-x,Y-y),u=(y-Y)*w/h,v=(X-x)*w/h;
    const points=[[x+u,y+v,z+dx],[x-u,y-v,z+dx],[X-u,Y-v,Z+dx],[X+u,Y+v,Z+dx]];
    quad(m,...(dx<0?points.reverse():points));
}
// Profile from front centre to the rear. Each step is [height, half width,
// half depth, x, z, side rise, back rise]. Chamfers give the shell its shape.
function half([y,w,d,x=0,z=0,rise=0,back=0],s) {
    return [[x,y,z+d],[x+s*w*.68,y+rise*.38,z+d*.947],[x+s*w*.97,y+rise*.86,z+d*.56],
        [x+s*w,y+rise,z],[x+s*w*.955,y+rise*.86+back*.14,z-d*.61],
        [x+s*w*.65,y+rise*.35+back*.65,z-d*.94],[x,y+back,z-d]];
}
function loft(rows,colors,top=3,base=1) {
    const rings=rows.map(r=>[...half(r,1),...half(r,-1).reverse().slice(1)]);
    for(let i=1;i<rows.length;i++){
        let m=colors[i-1];
        if(Array.isArray(m))m=[...m,...m.slice().reverse()];
        band(m,rings[i-1],rings[i]);
    }
    for(const [idx,mat] of [[0,top],[rows.length-1,base]]){
        if(mat==null)continue;
        const ring=rings[idx],o=[rows[idx][3]||0,rows[idx][0],rows[idx][4]||0];
        for(let i=0;i<12;i+=2) {
            if(idx!==0)quad(mat,ring[i],o,ring[i+2],ring[i+1]);
            else quad(mat,ring[i+2],o,ring[i],ring[i+1]);
        }
    }
}
function disc(x,y,z,rx,ry,plane,levels,n=8) {
    const rings=levels.map(([k,offset])=>Array.from({length:n+1},(_,j)=>{
        const a=Math.PI*2*(j+.5)/n,u=Math.cos(a)*rx*k,v=Math.sin(a)*ry*k;
        if(plane==='bottom')return [x+u,y-offset,z+v];
        if(plane==='side')return [x+offset,y+v,z-u];
        return [x+u,y+v,z+offset];
    }));
    for(let i=1;i<rings.length;i++){
        for(let j=0;j<n;j++)quad(levels[i-1][2],rings[i-1][j],rings[i-1][j+1],rings[i][j+1],rings[i][j]);
    }
}

// Helmet. The hard brow and the jaw have separate ridges, with the lenses
// recessed under the gold forehead plate. The rear shell wraps around both ears.
part('head',0,24);
loft([
    [31.86,1.89,1.97,0,-.18],[31.54,2.64,2.61,0,-.2],
    [30.83,3.05,2.95,0,-.17],[29.46,3.29,3.05,0,-.18],
    [27.45,3.27,3.0,0,-.17],[26.05,2.94,2.88,0,-.15],
    [24.94,2.31,2.61,0,-.04,.18,.51],[24.23,1.6,2.18,0,.33,.2,.72]
],[[16,15,14,15,13,12],[13,14,12,12,14,13],[12,13,11,10,11,13],[10,9,10,13,10,11],
   [9,10,9,9,12,13],[10,11,14,12,8,3],[9,7,10,9,1,1]],14,1);
pair(()=>{
    // Cowl edge and champagne forehead. Small centre notch and stepped temple.
    const crown=[[0,31.83,1.87],[1.56,31.61,1.96],[2.54,31.29,1.57],[3.05,30.74,1.18]];
    const brim=[[0,29.92,3.37],[.88,29.95,3.31],[2.02,31.05,2.62],[2.77,30.63,2.14]];
    const brow=[[0,28.56,3.68],[.49,28.32,3.63],[2.42,28.66,3.12],[2.89,29.03,2.31]];
    band([14,15,10],crown,brim);
    band([37,38,34],brim,brow);
    seam(32,brim[1],brim[2],.048,.026);
    seam(30,brim[1],brim[2],.014,.057);
    const visor=[[0,28.11,3.72],[.46,28.04,3.69],[2.38,28.34,3.27],[2.94,28.7,2.37]];
    band([36,33,32],brow,visor);
    const below=[[0,27.66,3.64],[.78,27.57,3.61],[2.46,27.85,3.14],[2.95,28.36,2.22]];
    band([35,0,1],visor,below);
    const lineA=[.52,28.025,3.72],lineB=[2.39,28.315,3.304];
    const lineC=[.82,27.67,3.681],lineD=[2.27,27.976,3.223];
    quad(58,lineA,lineC,lineD,lineB);
    quad(62,[.64,27.994,3.752],[.86,27.747,3.717],[2.24,28.003,3.279],[2.345,28.26,3.341]);
    seam(61,lineA,lineB,.029,.045);
    // Malar panels and inset mouth line.
    const cheek=[[0,26.24,3.79],[1.37,26.25,3.52],[1.96,26.65,3.19],[2.87,27.32,2.16]];
    const lip=[[0,25.74,3.76],[1.22,25.79,3.53],[1.77,25.52,3.23],[2.71,26.36,2.0]];
    band([35,34,36],below,cheek);
    band([34,34,32],cheek,lip);
    const mouth=[[0,25.57,3.72],[1.2,25.64,3.49],[1.74,25.43,3.21],[2.55,26.12,1.99]];
    band([0,1,2],lip,mouth);
    const chin=[[0,24.62,3.4],[.99,24.64,3.21],[1.52,24.99,2.99],[2.28,25.64,1.96]];
    band([34,33,12],mouth,chin);
    band([11,10,9],chin,[[0,24.06,2.88],[.96,24.11,2.69],[1.66,24.42,2.46],[2.39,25.38,1.48]]);
    quad(1,[0,24.06,2.88],[0,24.32,.31],[1.66,24.42,2.46],[.96,24.11,2.69]);
    quad(9,[1.66,24.42,2.46],[1.2,24.42,.95],[2.12,25.1,.58],[2.39,25.38,1.48]);
    quad(10,[1.52,24.99,2.99],[1.66,24.42,2.46],[2.39,25.38,1.48],[2.71,26.36,2]);
    seam(31,below[2],cheek[2],.026,.017);
    seam(26,cheek[2],lip[2],.038,.026);
    const edge=[crown[3],brim[3],brow[3],visor[3],below[3],cheek[3],lip[3],mouth[3],chin[3]];
    const trim=[[3.02,30.71,.89],[3.15,30.19,1.33],[3.32,29.04,1.3],[3.33,28.67,1.18],
        [3.27,28.28,1.01],[3.34,27.23,.84],[3.08,26.24,.68],[2.98,25.96,.61],[2.31,25.37,.37]];
    for(let i=1;i<edge.length;i++)quad([0,11,14,2,4,12,13,2,11][i],edge[i-1],edge[i],trim[i],trim[i-1]);
    disc(3.25,28.14,-.39,1.14,1.32,'side',[[1.13,-.31,9],[1,.1,3],[.91,.24,10],[.78,.32,14],[.56,.35,11],[.5,.37,12],[0,.37,11]],12);
    // Rear occipital seam, collar vents.
    relief=-.42;
    quad(12,[1.47,30.93,-3.04],[2.22,29.76,-3.11],[0,29.19,-3.36],[0,30.91,-3.19]);
    quad(2,[2.22,29.76,-3.11],[2.21,29.56,-3.12],[0,28.96,-3.37],[0,29.19,-3.36]);
    quad(14,[2.21,29.56,-3.12],[1.89,27.24,-3.09],[0,26.78,-3.32],[0,28.96,-3.37]);
    for(let j=0;j<3;j++){
        const y=26.51-j*.43;
        quad(2,[1.85,y+.41,-3.04+j*.15],[1.76,y+.22,-3.05+j*.15],[.2,y-.18,-3.27+j*.14],[.2,y,-3.28+j*.14]);
    }
    relief=0;
});
// Trim the helmet relative to the pauldrons while keeping its vanilla neck pivot.
for (const p of bone.faces)for(let i=1;i<13;i+=3){
    p[i]=+(.926*p[i]).toFixed(3);
    p[i+1]=+(24.07+(p[i+1]-24)*.935).toFixed(3);
    p[i+2]=+(.946*p[i+2]).toFixed(3);
}

// Rib cage, gorget and three overlapping abdominal leaves.
part('body',0,24);
loft([[25.8,1.82,1.66],[24.25,1.79,1.67],[23.62,2.17,1.95],[22.03,2.28,1.94]],
     [[2,4,1,3,2,1],[11,5,2,6,1,10],1],1,1);
loft([[23.56,3.42,1.98],[22.39,4.41,2.48],[19.28,4.28,2.41],
     [16.71,3.61,2.02],[14.09,3.07,1.88],[12.49,3.64,2.19],[11.04,2.81,1.96,0,0,.42,.26]],
     [[12,14,12,1,14,12],[11,12,10,1,10,9],[1,2,3,9,2,1],[8,20,3,1,9,2],[10,13,10,12,13,10],[9,11,2,10,9,8]],10,1);
pair(()=>{
    const collar=[[0,23.01,2.27],[1.51,23.26,2.18],[2.56,23.85,1.79],[4.09,23.49,.73]];
    const swell=[[0,21.62,3.32],[1.52,21.86,3.32],[3.51,22.47,2.83],[4.66,22.16,1.58]];
    const ridge=[[0,19.03,3.42],[1.66,19.47,3.24],[3.73,20.33,2.83],[4.63,21.1,1.55]];
    const lower=[[0,18.1,2.94],[1.77,18.25,2.81],[3.68,19.16,2.48],[4.52,20.65,1.59]];
    band([13,15,14],collar,swell);
    band([14,16,13],swell,ridge);
    band([12,13,11],ridge,lower);
    const cut=[[0,17.91,2.79],[1.75,18.07,2.72],[3.73,18.94,2.33],[4.53,20.49,1.45]];
    band([4,5,2],lower,cut);
    band([1,1,1],cut,[[0,17.81,2.49],[1.74,17.88,2.49],[3.69,18.79,2.18],[4.28,20.28,1.06]]);
    for(let i=0;i<3;i++) seam([26,25,4][i],collar[i],collar[i+1],.048,.036);
    seam(0,[1.6,23.24,2.24],[2.22,23.95,1.82],.16,.02);
    seam(60,[1.65,23.28,2.24],[2.17,23.86,1.9],.044,.08);
    quad(13,[1.97,24.63,.8],collar[1],collar[2],[2.24,24.03,.52]);
    seam(17,[2.57,23.8,1.83],[3.98,23.46,.84],.052,.04);
    // Inlaid segmented side armour, twin torso lights and lateral gold trim.
    for(let j=0;j<3;j++){
        const y=17.73-j*1.54,x=3.7-j*.27,z=2.48-j*.095;
        const a=[[0,y,z+.12],[1.54-j*.18,y+.12,z+.028],[x-.08,y+1.02,z-.35],[x+.32,y+1.53,1.38]];
        const b=[[0,y-1.12,z+.065],[1.29-j*.14,y-1.01,z],[x-.52,y+.07,z-.44],[x+.05,y+.79,1.29]];
        band([11,12,10],a,b);
        band([20,5,3],b,b.map(([u,v,w])=>[u-.01,v-.15,w-.14]));
        seam(22,a[0],a[1],.04,.024);
        seam(26,b[1],b[2],.042,.046);
        quad(13,[x+.36,y+1.67,1.5],[x+.04,y+.68,1.23],[x+.04,y+.96,-.39],[x+.38,y+1.92,-.68]);
    }
    const port=[[1.75,17.39,2.58],[2.44,18.28,2.56],[3.59,18.83,2.32],
        [3.33,17.82,2.33],[2.32,17.18,2.55]];
    function inlet(k,lift){return port.map(([x,y,z])=>[2.64+(x-2.64)*k,17.91+(y-17.91)*k,2.54+(z-2.45)*k+lift]);}
    for(const [a,b,z,m] of [[1.09,.93,0,5],[.93,.74,.05,1],[.74,.54,.1,50],[.54,.33,.15,58],[.33,0,.2,61]]){
        const outside=inlet(a,z),inside=inlet(b,z+.05);
        for(let i=0;i<5;i++)quad(m,outside[i],inside[i],inside[(i+1)%5],outside[(i+1)%5]);
    }
    quad(11,[1.03,14.24,2.28],[1.76,12.68,2.28],[3.31,13.67,1.91],[3.39,15.97,1.89]);
    quad(12,[3.39,15.97,1.89],[3.31,13.67,1.91],[3.42,13.41,.04],[3.57,15.87,.4]);
    relief=.7;
    seam(6,[1.51,14.03,2.36],[3.24,15.65,2.01],.056,.07);
    seam(28,[2.01,13.91,2.26],[3.21,15.21,1.97],.085,.04);
    seam(60,[2.44,13.87,2.21],[2.86,14.39,2.12],.069,.05);
    quad(13,[0,12.95,2.32],[0,11.02,2.22],[1.19,11.28,2.11],[2.13,13.26,2.27]);
    quad(11,[2.13,13.26,2.27],[1.19,11.28,2.11],[3.33,12.06,1.8],[3.29,13.84,1.9]);
    seam(1,[0,12.78,2.37],[2.17,13.13,2.33],.08,.032);
    relief=0;
    // Armour at the sides of the chest.
    const outer=[[4.15,23.48,-1.1],[4.54,22.16,-1.07],[4.42,21.05,-1.06],[4.3,20.29,-.76]];
    band([14,13,10],outer,[collar[3],swell[3],ridge[3],lower[3]]);
    // Powered reactor with a shallow V in the rim and bevelled corners.
    const core=(k,z)=>[[0,1.04],[1.36,1.25],[1.67,.85],[.48,-1.29],[0,-1.42]].map(([x,y])=>[x*k,20.56+k*y,z-.065*x*k]);
    for(const [a,b,z,Z,m] of [[1.1,1.02,3.3,3.57,11],[1.02,.93,3.57,3.66,4],[.93,.82,3.66,3.7,1],
        [.82,.76,3.7,3.74,57],[.76,.66,3.74,3.81,59],[.66,.57,3.81,3.82,61],[.57,0,3.82,3.88,63]]){
        const u=core(a,z),v=core(b,Z);
        for(let i=0;i<4;i++)quad(m,u[i],v[i],v[i+1],u[i+1]);
    }
    // Shoulder blades and a tapering spine.
    relief=-.73;
    quad(12,[4,23.34,-1.51],[3.7,20.44,-2.37],[0,18.95,-3.04],[0,23.26,-2.29]);
    quad(9,[3.72,20.44,-2.36],[3.83,18.64,-2.12],[0,18.27,-2.78],[0,18.95,-3.04]);
    relief=-.16;
    seam(4,[2.26,23.24,-2.35],[0,21.49,-3],.106,-.04);
    seam(60,[1.26,22.5,-2.74],[.34,21.74,-2.99],.056,-.04);
    relief=-.95;
    for(let j=0;j<4;j++){
        const y=18.35-j*1.38,z=-2.74+j*.11,w=3.42-j*.19;
        quad(12,[w,y+.5,z+.59],[w-.35,y-.53,z+.68],[0,y-1.1,z],[0,y,z-.04]);
        quad(4,[w-.35,y-.53,z+.68],[w-.4,y-.66,z+.73],[0,y-1.28,z+.08],[0,y-1.1,z]);
        quad(3,[.52,y-.11,z-.05],[.38,y-1.16,z-.08],[0,y-1.26,z-.1],[0,y+.05,z-.11]);
    }
    relief=0;
});

// Articulated arms, boots and flush rear flight vanes. The pivots match HumanoidModel.
pair(s=>{
    part(s<0?'right_arm':'left_arm',s*5,22);
    loft([[23.38,1.51,1.64,5.23],[21,1.76,1.97,5.37],[19.39,1.55,1.73,5.42],
          [17.52,1.4,1.54,5.39],[16.33,1.37,1.43,5.39],[13.53,1.1,1.26,5.46]],
        [10,[11,13,9,2,10,11],[13,12,9,4,1,2],[1,2,4,1,2,1],11],9,2);
    loft([[24.22,1.05,1.35,5.05],[23.73,1.79,1.93,5.22],[22.67,2.2,2.39,5.37],
          [21.21,2.21,2.25,5.46,-.04,.23,.05],[20.74,1.95,2.02,5.51,0,.11],[20.55,1.73,1.94,5.51]],
        [[16,16,15,14,13,12],[15,16,14,14,13,13],[14,14,12,12,13,12],[11,10,10,10,10,9],[3,4,25,3,2,1]],15,9);
    relief=.37;
    quad(27,[6.17,20.68,2.03],[5.95,18.24,1.75],[6.66,19.22,1.72],[6.94,20.58,1.64]);
    quad(14,[4.68,20.54,1.97],[4.42,18.1,1.49],[5.3,17.89,1.7],[6.17,20.68,1.98]);
    seam(4,[5.4,18.14,1.73],[6.17,20.68,1.99],.061,.05);
    relief=0;
    disc(6.73,17.27,-.18,.72,.83,'side',[[1.12,-.1,1],[1,.14,5],[.62,.24,10],[0,.28,11]]);
    loft([[17.55,1.41,1.58,5.48,0,.2],[16.81,1.75,1.86,5.58],[15.43,1.65,1.72,5.61],
          [13.51,1.28,1.39,5.66],[12.93,1.21,1.29,5.71],[12.68,1.17,1.22,5.71]],
        [[4,6,4,2,1,2],[14,15,12,13,11,10],[13,14,11,10,13,11],[10,13,13,5,11,10],[2,1,4,1,2,1]],1,1);
    relief=.28;
    quad(10,[5.09,17.14,1.83],[5.7,13.07,1.41],[6.48,15.28,1.72],[6.65,16.97,1.82]);
    quad(15,[5.32,17.06,1.89],[5.76,13.57,1.54],[6.29,15.5,1.81],[6.53,16.92,1.88]);
    seam(5,[5.33,13.52,1.43],[4.46,16.62,1.79],.093,.05);
    seam(27,[5.49,13.29,1.45],[4.81,16.74,1.87],.052,.042);
    seam(1,[5.88,14.48,1.75],[6.16,16.04,1.93],.126,.05);
    seam(60,[5.9,14.8,1.79],[6.09,15.92,1.96],.049,.054);
    relief=0;
    // Separate knuckles, thumb and a recessed palm emitter facing along the forearm.
    loft([[12.84,1.14,1.27,5.69],[12.13,1.39,1.49,5.71],[10.46,1.24,1.32,5.71],
          [10.17,1.02,1.04,5.71]],[[11,13,10,11,10,11],[10,11,9,12,14,12],2],1,1);
    relief=.52;
    for(let j=0;j<4;j++){
        const x=4.51+.61*j,y=10.32+Math.abs(j-1)*.11,z=1.52-Math.abs(j-1.5)*.11;
        quad(13,[x,11.9,z],[x+.045,y,z-.09],[x+.54,y,z-.09],[x+.55,11.9,z]);
        front(2,x,x+.55,11.15,11.25,z+.01);
        front(16,x+.03,x+.5,11.78,11.94,z+.04);
    }
    quad(11,[4.69,12.51,1.16],[4.08,11.65,1.19],[4.28,10.91,1.41],[5.11,11.61,1.69]);
    relief=0;
    disc(5.71,10.19,0,1.19,1.13,'bottom',[[1,.02,4],[.91,.13,1],[.76,.17,57],[.59,.21,60],[.4,.24,63],[0,.25,63]],12);

    const h=1.9;
    part(s<0?'right_leg':'left_leg',s*h,12);
    loft([[12.74,1.65,1.73,h],[11.37,1.85,2.06,h+.02],[9.71,1.8,2.01,h+.08],
          [7.36,1.51,1.68,h+.05],[6.84,1.44,1.61,h],[5.6,1.48,1.66,h],[2,1.25,1.37,h]],
        [[9,11,10,9,10,9],[12,13,12,10,12,11],[11,12,13,10,9,8],[1,4,2,2,1,1],2,1],10,1);
    // Long tapered thigh insets with a fine gold stripe set into the red casing.
    relief=.45;
    quad(14,[1.39,11.44,2.12],[.66,10.35,1.96],[1.27,7.48,1.79],[2.96,11.21,2.23]);
    quad(10,[2.96,11.21,2.23],[1.27,7.48,1.79],[2.04,7.29,1.88],[3.41,10.11,1.89]);
    quad(15,[2.94,11.4,2.22],[1.94,7.41,1.91],[3.03,7.57,1.68],[3.74,10.42,.85]);
    quad(27,[2.85,11.11,2.26],[1.78,7.68,1.95],[2.29,8.16,2.05],[3.27,10.51,2.13]);
    seam(6,[2.23,8.06,2.07],[3.31,10.57,2.14],.048,.03);
    seam(3,[1.68,7.71,1.98],[2.71,11.12,2.26],.055,.036);
    seam(60,[2.63,10.52,2.26],[2.85,11.22,2.29],.048,.04);
    relief=0;
    loft([[6.58,1.43,1.58,h],[5.26,1.63,1.86,h,-.16],[4.3,1.57,1.91,h,-.25],
          [2.13,1.22,1.48,h,-.13],[1.3,1.31,1.52,h]],
        [[9,12,11,2,12,11],[14,13,10,10,12,13],[12,13,12,10,11,9],[2,5,10,2,3,1]],1,1);
    relief=.45;
    quad(13,[.77,5.41,1.74],[1.72,1.26,1.65],[2.34,1.51,1.61],[3.2,5.23,1.67]);
    quad(15,[1.36,5.31,1.85],[1.91,1.31,1.76],[2.12,1.62,1.76],[2.73,5.27,1.81]);
    seam(27,[2.39,2.09,1.64],[3.19,5.12,1.62],.074,.053);
    seam(4,[1.58,1.62,1.68],[.82,5.18,1.78],.058,.05);
    relief=0;
    loft([[7.5,.92,.44,h,1.64],[6.66,1.48,.55,h,1.69],[5.66,1.09,.55,h,1.56],[5.11,.46,.39,h,1.54]],
         [[15,14,11,10,1,1],[13,12,10,10,1,1],[10,9,2,1,1,1]],10,1);
    seam(6,[1.01,6.34,2.18],[1.93,5.73,2.19],.038,.03);
    seam(6,[1.93,5.73,2.19],[2.88,6.39,2.16],.038,.03);
    loft([[2.02,1.18,1.45,h,.06],[1.49,1.44,1.74,h,.23],[1.04,1.58,2.41,h,.87],
        [.52,1.64,2.61,h,1.03],[.25,1.64,2.63,h,1.03],[.01,1.59,2.52,h,1]],
        [[12,13,12,11,10,10],[14,13,11,11,10,11],[15,14,13,12,13,12],[9,10,4,9,1,10],2],10,1);
    disc(h,.01,0,1.26,1.37,'bottom',[[1,0,1],[.87,.06,56],[.68,.08,60],[0,.09,62]]);
    part('jet'+s,s*h,12);
    loft([[.01,1.07,1.16,h],[-.54,1.15,1.18,h],[-1.8,.72,.83,h],[-3.92,.09,.18,h]],
        [63,61,58],60,58);

    part('fin'+s,s*2.62,21);
    loft([[23.68,.53,.48,2.76,-1.98],[23.19,1.23,.85,2.74,-2.41],
        [21.43,1.31,.99,2.77,-2.57],[18.68,.89,.74,2.46,-2.63],[18.32,.72,.63,2.46,-2.66]],
        [[9,13,15,14,14,15],[10,11,12,11,13,14],[1,10,11,12,13,11],[1,1,2,1,3,2]],12,1);
    quad(2,[3.46,22.8,-3.37],[2.89,19.21,-3.53],[2.27,19.1,-3.52],[2.26,22.06,-3.64]);
    quad(57,[3.27,22.48,-3.47],[2.76,19.49,-3.58],[2.46,19.42,-3.57],[2.4,22.11,-3.72]);
    quad(61,[3.03,22.24,-3.63],[2.69,19.89,-3.62],[2.56,19.76,-3.62],[2.53,22.09,-3.76]);
    seam(27,[3.61,22.89,-3.31],[3.19,19.95,-3.44],.062,-.1);
    disc(2.46,18.32,-2.66,.78,.66,'bottom',[[1,0,1],[.88,.08,57],[.65,.1,61],[0,.12,63]]);
});
const json=bones.map(({name,x,y,faces})=>
    '{"name":"'+name+'","x":'+x+',"y":'+y+',"faces":[\n'+faces.map(f=>JSON.stringify(f)).join(',\n')+'\n]}');
writeFileSync(new URL('arc_suit.json',assets),'[\n'+json.join(',\n')+'\n]\n');
console.log('Armor model:',bones.length,'bones,',bones.reduce((n,p)=>n+p.faces.length,0),'quads');
