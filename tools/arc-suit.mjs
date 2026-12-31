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
// Each of the 64 palette materials occupies a 64x64 tile in a 512x512 atlas,
// giving every standard CubeListBuilder cuboid ample UV margin with zero tile bleed.
const TILE_SIZE = 64;
const ATLAS_SIZE = TILE_SIZE * 8;
function tile(t,u,v,mode='normal') {
    if(mode==='glow') return t>=56 ? palette[t] : null;
    if(t>=56) return palette[mode==='dark'?([0,0,1,1,2,2,3,3][t-56]):t];
    if(t<3 || t>=48)return palette[t];
    const x=(u>>1)&3,y=(v>>1)&3;
    const value=1+(.038*(1-y)) + ((x+3*y+t)%5===1?.045:0);
    return palette[t].map(c=>Math.min(255,Math.round(c*value)));
}
png('arc',ATLAS_SIZE,(x,y)=>tile((y>>6)*8+(x>>6),x&63,y&63,'normal'));
png('arc_dark',ATLAS_SIZE,(x,y)=>tile((y>>6)*8+(x>>6),x&63,y&63,'dark'));
png('arc_glow',ATLAS_SIZE,(x,y)=>tile((y>>6)*8+(x>>6),x&63,y&63,'glow'));
// Both sets of first-person arm UVs, including slim sleeves.
png('arc_liner',64,(x,y)=>{
    const left=y>=48;
    let u=x-(left?32:40),v=y-(left?48:16);
    if(u<0||u>=16||v<0||v>=16)return null;
    const side=u>>2;
    u%=4;
    if(left)u=3-u;
    let m=[11,13,15,10,14,13,26,27,2,13,15,14,11,3,14,11][v];
    if(v>=9&&v<=12){
        if(u===0)m=26;
        if((side===1||side===3)&&u===1)m=[4,58,61,4][v-9];
        if((side===0||side===2)&&u===2)m=[5,60,58,5][v-9];
        if(u===3)m=10;
    }
    return tile(m,u*2,v,'normal');
});

// Direction bitmask matching net.minecraft.core.Direction order:
// DOWN(top in Y-down)=1, UP(bottom)=2, NORTH(front)=4, SOUTH(back)=8, WEST(right)=16, EAST(left)=32.
const DIR_TOP=1, DIR_BOTTOM=2, DIR_FRONT=4, DIR_BACK=8, DIR_RIGHT=16, DIR_LEFT=32;
const round3=n=>Math.round(n*1000)/1000;
const bones=[];
let bone;
function part(name,x,y) {
    bone={name,x,y,boxes:[]};bones.push(bone);
}
function cuboid(m,mask,ox,oy,oz,w,h,d){
    if(!Number.isInteger(m)||m<0||m>63)throw Error('Unknown material '+m);
    if(!Number.isInteger(mask)||mask<=0||mask>63)throw Error('Invalid face mask '+mask);
    if(!(w>0&&h>0&&d>0))throw Error('Non-positive box size in '+bone.name);
    if(2*(w+d)+2>TILE_SIZE||d+h+2>TILE_SIZE)throw Error('Box exceeds tile UV margin in '+bone.name);
    bone.boxes.push([m,mask,round3(ox),round3(oy),round3(oz),round3(w),round3(h),round3(d)]);
}
// Positions are in player skin pixels, measured up from the soles.
// Emits standard ModelPart cuboids (Y-down, -Z front) grouped by face material.
function box(m,x,y,z,w,h,d,top=m,side=m,bottom=m,back=m){
    const ox=x-w/2-bone.x;
    const oy=bone.y-(y+h);
    const oz=-(z+d/2);
    const byMat=new Map();
    const add=(mat,bit)=>byMat.set(mat,(byMat.get(mat)||0)|bit);
    add(m,DIR_FRONT);
    add(back,DIR_BACK);
    add(side,DIR_RIGHT|DIR_LEFT);
    add(top,DIR_TOP);
    add(bottom,DIR_BOTTOM);
    for(const [mat,mask] of byMat) cuboid(mat,mask,ox,oy,oz,w,h,d);
}
// Flush pixel inlays. Coalesce adjacent pixels of a row into a single front-face cuboid.
function panel(x,top,z,unit,colors,rows){
    for(const [i,row] of rows.entries()){
        if(row.length!==rows[0].length)throw Error('Row length: '+row);
        const y=top-i*unit;
        let start=0;
        while(start<row.length){
            const c=row[start];let end=start+1;
            while(row[end]===c)end++;
            if(c!=='.'){
                const l=x+(start-row.length/2)*unit,r=x+(end-row.length/2)*unit;
                cuboid(colors[c],DIR_FRONT,l-bone.x,bone.y-y,-z,r-l,unit,0.05);
            }
            start=end;
        }
    }
}
const signs=[-1,1];
// 8 x 8 helmet with a stepped brow over a recessed, two-piece eye slit.
part('head',0,24);
box(12,0,24.15,0,8,8,7.9,15,13,9,12);
box(14,0,31.62,0,8.12,.58,8.02,15,14,12);
box(11,0,24.08,-.04,7.86,.65,7.86,13,10,2);
box(26,0,25,4,6,6,.4,28,25,24);
box(33,0,24.58,4.02,4.12,.75,.52,35,25,24);
box(14,0,30,4.09,2,2,.39,16,13,11);
box(13,0,29.5,4.16,1,.53,.31,15,12,12);
for(const s of signs){
    box(28,s*2.25,30.5,4.01,1.5,1,.44,30,26,25);
    box(13,s*3.5,25.55,3.88,1,4.55,.36,16,12,10);
    box(11,s*3.52,24.53,3.81,.97,1.12,.39);
    box(1,s*1.84,27.45,4.2,2.55,1.13,.24,24,2,25);
    box(58,s*1.8,27.66,4.32,2.12,.54,.12);
    box(62,s*1.81,27.79,4.39,1.96,.34,.06);
    box(1,s*2.58,28.45,4.19,1.03,.36,.24);
    box(60,s*2.49,28.15,4.32,.74,.28,.11);
    box(11,s*2.8,24.54,4.08,.56,1.46,.47,13,10,9);
    box(12,s*2.26,24.55,4.1,.53,.94,.42,13,11,9);
    box(10,s*4.03,26.35,-.43,.28,3.65,3.6);
    box(2,s*4.13,26.87,-.43,.29,2.64,2.59);
    box(14,s*4.31,27.16,-.43,.25,2.03,2,16,13,10);
    box(11,s*4.02,27.56,2.62,.15,.67,2.68);
    box(10,s*2.72,25.33,-3.95,1,3.54,.18);
    box(14,s*2.72,29.38,-3.95,1,2.21,.18);
}
panel(0,31.5,4.26,.5,{s:26,b:27,g:28,h:29,w:30,a:35,m:34,d:25,k:1},[
    'bwhh....hhwb','bghh....hhgb','bghh....hhgb','bghhh..hhhgb',
    'bgghhhhhgggb','sggggggggggs','ddbbggggbbdd','.....gg.....',
    '.....aa.....','shgggaaggggs','dsgggaagggsd','dsggmmmmggsd',
    'dbaammmmaabd','dbmmmmmmmmbd'
]);
box(1,0,25.5,4.28,3.1,.24,.16);
for(const s of signs)box(24,s*1.72,25.24,4.3,.44,.32,.16);
box(34,0,24.65,4.24,3.9,.62,.17,35,25,24);
box(27,0,24.69,4.35,2.8,.5,.09);
box(13,0,29.55,-3.98,4.3,1.97,.21,14,11,10);
for(let j=0;j<3;j++)box(2,0,25.45+j*.91,-3.99,4.14,.38,.22,4,2,1);

// Chest and waist. Physical layers carry the highlights, pixel steps form the triangle.
part('body',0,24);
box(2,0,11.9,0,7.96,12.05,4.1,4,1,1);
box(1,0,23.51,.05,4.38,1.2,3.9);
box(13,0,18.33,0,8.66,5.39,4.86,15,12,9,12);
box(14,0,19.25,2.52,8.47,3.8,.52,16,12,10);
box(15,0,22.55,2.78,7.68,.54,.16,16,12,10);
box(10,0,23.04,2.43,4.03,.7,.32);
for(const s of signs){
    box(16,s*3.49,22.87,2.81,1.44,.46,.22);
    box(11,s*3.72,18.67,2.52,1.18,.63,.28);
    box(25,s*3.8,19.27,2.8,.76,.34,.18);
    box(59,s*2.49,23.06,2.69,.54,.27,.13);
    box(12,s*3.59,13.41,.02,1.15,5.18,4.22,14,11,9);
    box(26,s*3.57,14.25,2.11,.62,2.48,.36);
    box(28,s*3.01,13.87,2.24,.65,1.36,.31);
    box(1,s*3.2,17.27,2.26,1.45,1.1,.38);
    box(59,s*3.18,17.57,2.45,.8,.48,.19);
}
for(let j=0;j<3;j++){
    box(11+j,0,13.58+j*1.62,0,5.79+j*.3,1.4,4.72+j*.12,14,10,8,10);
    box(14,0,14.6+j*1.62,2.36+j*.06,4.16+j*.51,.36,.19);
    box(12,0,13.62+j*1.62,-2.32-j*.06,4.8,1.3,.44,14,11,8);
}
box(10,0,11.78,.01,8.14,1.64,4.51,12,10,8);
box(2,0,12.1,2.34,7.98,.88,.39);
box(13,0,11.84,2.5,3.13,1.31,.49,15,12,9);
box(26,0,12.38,2.76,1.9,.36,.17);
box(11,0,18.88,2.85,3.93,3.44,.38,13,10,9);
panel(0,22.37,3.07,.35,{m:5,d:1,t:57,c:60,w:63},[
    'mdddddddddm','dtttttttttd','dtcwwwwwctd','.dtcwwwctd.','.dtcwwwctd.',
    '..dtcwctd..','..dtcwctd..','...dtctd...','....dtd....','.....d.....'
]);
box(4,0,18.76,-2.41,1.42,4.73,.41,5,2,1);
box(60,0,20.17,-2.69,.47,2.38,.19);
for(const s of signs){
    const a=6*s;
    part(s<0?'right_arm':'left_arm',5*s,22);
    box(2,a,10.31,0,3.78,13.26,3.82,12,1,1);
    box(27,a,17.82,0,3.91,3.49,3.96,28,26,24);
    box(14,a-s*.62,18.38,2,2.56,2.69,.32,16,13,10);
    box(13,a+s*.25,20.85,0,4.55,3.16,4.83,16,13,10);
    box(15,a+s*.25,23.54,.02,4.38,.59,4.67,16,14,11);
    box(16,a+s*.25,23.27,2.42,3.75,.52,.18);
    box(10,a+s*.25,20.55,0,4.43,.54,4.51);
    box(25,a+s*2.53,21.56,0,.2,1.48,3.1);
    box(28,a+s*2.63,21.96,0,.15,.67,2.3);
    box(3,a,16.37,0,3.93,.87,3.98,4,2,1);
    box(13,a,12.45,0,4.03,4.12,4.13,15,12,9,13);
    box(15,a,15.85,0,4.16,.69,4.26,16,14,11);
    box(11,a,12.35,0,4.11,.55,4.18);
    box(27,a-.91*s,13.44,2.09,.54,2.5,.2,29,26,24);
    box(10,a+.34*s,13.11,2.12,1.18,2.58,.26);
    box(2,a+.34*s,13.48,2.28,.64,1.92,.19);
    box(60,a+.34*s,14,2.42,.41,1.11,.12);
    box(12,a,10.1,0,3.85,2.05,3.87,14,11,10);
    box(14,a,10.4,1.97,3.7,1.1,.29,16,12,10);
    for(let j=-1;j<=1;j++)box(10,a+j*.97,10.4,2.12,.18,1.05,.08);
    box(2,a,9.95,0,2.89,.25,2.96);
    box(57,a,9.81,0,2.06,.2,2.04);
    box(62,a,9.71,0,1.36,.17,1.35);

    const h=2.02*s;
    part(s<0?'right_leg':'left_leg',s*1.9,12);
    box(1,h,.35,0,3.77,11.89,3.97);
    box(12,h,7.27,0,3.9,4.48,4.12,13,11,9);
    box(14,h-.35*s,7.67,2.04,2.43,3.61,.39,15,12,10);
    box(27,h+1.07*s,8.26,2.09,.89,3.16,.36,29,26,24);
    box(28,h+.43*s,7.71,2.18,.61,1.44,.29);
    box(26,h+1.91*s,8.97,.1,.35,2.03,2.59);
    box(3,h,5.85,.05,3.85,1.26,4.21);
    box(13,h,5.68,2.11,3.39,1.81,.84,16,12,10);
    box(15,h,6.44,2.53,2.5,.74,.16);
    box(12,h,1.29,0,3.88,4.46,4.24,13,11,9);
    box(14,h,1.55,2.15,2.81,3.88,.44,16,12,10);
    box(27,h+s*.94,2.28,2.41,.5,2.56,.19);
    box(11,h,2,-2.1,2.52,2.98,.29);
    box(14,h,.39,.43,3.97,1.34,5.39,15,13,10);
    box(2,h,0,.46,3.98,.45,5.41,3,2,1);
    box(16,h,1.23,3.11,2.87,.47,.17);
    box(59,h,-.07,0,2.14,.12,2.03);

    part('jet'+s,s*1.9,12);
    box(62,h,-.85,0,2.14,.9,2.03);
    box(60,h,-1.89,0,1.57,1.15,1.51);
    box(58,h,-3.13,0,.84,1.38,.84);

    const f=2.62*s;
    part('fin'+s,f,21);
    box(11,f,18.07,-2.96,2.65,5.25,1.53,15,12,1);
    box(14,f,19.26,-3.75,2.6,3.97,.52,15,13,10);
    box(2,f,19.59,-4.02,1.56,2.97,.25);
    box(59,f,20.06,-4.15,.63,2.03,.16);
    box(26,f,18.96,-3.14,2.61,.39,1.55);
    box(1,f,17.81,-3.02,2.34,.51,1.63);
    box(60,f,17.69,-3.02,1.56,.2,.91);
}
const json=bones.map(({name,x,y,boxes})=>
    '{"name":"'+name+'","x":'+x+',"y":'+y+',"boxes":[\n'+boxes.map(b=>JSON.stringify(b)).join(',\n')+'\n]}');
writeFileSync(new URL('arc_suit.json',assets),'[\n'+json.join(',\n')+'\n]\n');
const faceCount=bones.reduce((n,p)=>n+p.boxes.reduce((k,b)=>{let m=b[1],c=0;while(m){c+=m&1;m>>=1;}return k+c;},0),0);
console.log('Armor model:',bones.length,'bones,',bones.reduce((n,p)=>n+p.boxes.length,0),'cuboids,',faceCount,'quads');
