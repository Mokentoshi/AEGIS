
import {createRequire} from 'node:module'
const req=createRequire(new URL('../frontend/package.json',import.meta.url))
const sharp=req('sharp')
const files=['dashboard','transfer','review','completed','risk']
const frames=await Promise.all(files.map(name=>sharp('docs/media/'+name+'.png').resize(900,625).removeAlpha().raw().toBuffer()))
await sharp(Buffer.concat(frames),{raw:{width:900,height:625*frames.length,channels:3,pageHeight:625}}).gif({delay:[1600,1400,2000,1800,1600],loop:0}).toFile('docs/media/demo.gif')
