// Same-origin FFmpeg controller worker for @ffmpeg/ffmpeg 0.12.x
const T = {
  LOAD:"LOAD", EXEC:"EXEC", WRITE_FILE:"WRITE_FILE", READ_FILE:"READ_FILE",
  DELETE_FILE:"DELETE_FILE", RENAME:"RENAME", CREATE_DIR:"CREATE_DIR",
  LIST_DIR:"LIST_DIR", DELETE_DIR:"DELETE_DIR", ERROR:"ERROR",
  PROGRESS:"PROGRESS", LOG:"LOG", MOUNT:"MOUNT", UNMOUNT:"UNMOUNT"
};
let ffmpegCore;

async function loadCore(config) {
  let coreURL = config.coreURL;
  if (!coreURL) coreURL = "https://cdn.jsdelivr.net/npm/@ffmpeg/core@0.12.6/dist/umd/ffmpeg-core.js";
  try {
    importScripts(coreURL);
  } catch (classicWorkerError) {
    try {
      const module = await import(coreURL);
      self.createFFmpegCore = module.default;
    } catch (moduleError) {
      throw new Error("Could not load FFmpeg core: " + moduleError.message);
    }
  }
  if (!self.createFFmpegCore) throw new Error("Could not initialize FFmpeg core.");
  const wasmURL = config.wasmURL || coreURL.replace(/\.js$/i, ".wasm");
  const workerURL = config.workerURL || coreURL.replace(/\.js$/i, ".worker.js");
  ffmpegCore = await self.createFFmpegCore({
    mainScriptUrlOrBlob: coreURL + "#" + btoa(JSON.stringify({wasmURL, workerURL}))
  });
  ffmpegCore.setLogger(data => self.postMessage({type:T.LOG,data}));
  ffmpegCore.setProgress(data => self.postMessage({type:T.PROGRESS,data}));
  return true;
}

self.onmessage = async event => {
  const {id,type,data={}} = event.data || {};
  try {
    if (type !== T.LOAD && !ffmpegCore) throw new Error("FFmpeg is not loaded.");
    let result;
    switch(type) {
      case T.LOAD:
        result = await loadCore(data);
        break;
      case T.EXEC:
        ffmpegCore.setTimeout(data.timeout ?? -1);
        ffmpegCore.exec(...(data.args || []));
        result = ffmpegCore.ret;
        ffmpegCore.reset();
        break;
      case T.WRITE_FILE:
        ffmpegCore.FS.writeFile(data.path, data.data);
        result = true;
        break;
      case T.READ_FILE:
        result = ffmpegCore.FS.readFile(data.path, {encoding:data.encoding || "binary"});
        break;
      case T.DELETE_FILE:
        ffmpegCore.FS.unlink(data.path);
        result = true;
        break;
      case T.RENAME:
        ffmpegCore.FS.rename(data.oldPath,data.newPath);
        result = true;
        break;
      case T.CREATE_DIR:
        ffmpegCore.FS.mkdir(data.path);
        result = true;
        break;
      case T.LIST_DIR: {
        const names=ffmpegCore.FS.readdir(data.path);
        result=names.map(name=>{
          const stat=ffmpegCore.FS.stat(data.path.replace(/\/$/,"")+"/"+name);
          return {name,isDir:ffmpegCore.FS.isDir(stat.mode)};
        });
        break;
      }
      case T.DELETE_DIR:
        ffmpegCore.FS.rmdir(data.path);
        result = true;
        break;
      case T.MOUNT: {
        const fs=ffmpegCore.FS.filesystems[data.fsType];
        if(!fs) throw new Error("Unsupported filesystem: "+data.fsType);
        ffmpegCore.FS.mount(fs,data.options,data.mountPoint);
        result=true;
        break;
      }
      case T.UNMOUNT:
        ffmpegCore.FS.unmount(data.mountPoint);
        result=true;
        break;
      default:
        throw new Error("Unknown FFmpeg worker message: "+type);
    }
    const transfers=[];
    if(result instanceof Uint8Array) transfers.push(result.buffer);
    self.postMessage({id,type,data:result},transfers);
  } catch(error) {
    self.postMessage({id,type:T.ERROR,data:String(error?.message || error)});
  }
};