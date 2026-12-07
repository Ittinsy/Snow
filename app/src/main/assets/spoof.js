(function () {
  var CFG0 = __CFG__;
  var core = function (CFG, SRC) {
    var TZ = CFG.tz;
    var LANGS = CFG.langs;
    var NAV = typeof Navigator !== 'undefined' ? Navigator : typeof WorkerNavigator !== 'undefined' ? WorkerNavigator : null;
    var NAVP = NAV ? NAV.prototype : null;
    var ND = Date;
    var DP = ND.prototype;
    var NDTF = Intl.DateTimeFormat;
    var nParse = ND.parse;
    var nUTC = ND.UTC;
    var DAY = 86400000;
    var DAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
    var MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
    var LOC;
    try { new NDTF(LANGS[0]); LOC = LANGS[0]; } catch (e) { LOC = 'en-US'; }

    var natives = {};
    ['getTime', 'setTime', 'getFullYear', 'getMonth', 'getDate', 'getHours', 'getMinutes', 'getSeconds', 'getMilliseconds',
      'getUTCFullYear', 'getUTCMonth', 'getUTCDate', 'getUTCDay', 'getUTCHours', 'getUTCMinutes', 'getUTCSeconds', 'getUTCMilliseconds',
      'setUTCFullYear', 'setUTCMonth', 'setUTCDate', 'setUTCHours', 'setUTCMinutes', 'setUTCSeconds', 'setUTCMilliseconds',
      'toLocaleString', 'toLocaleDateString', 'toLocaleTimeString'
    ].forEach(function (n) { natives[n] = DP[n]; });

    function def(obj, name, fn, len) {
      if (typeof obj[name] === 'function') masked.set(fn, obj[name]);
      Object.defineProperty(fn, 'name', { value: name, configurable: true });
      Object.defineProperty(fn, 'length', { value: len, configurable: true });
      Object.defineProperty(obj, name, { value: fn, writable: true, configurable: true, enumerable: false });
    }

    var masked = new WeakMap();
    var nativeToString = Function.prototype.toString;
    var maskedToString = new Proxy(nativeToString, {
      apply: function (target, self, args) {
        var original = masked.get(self);
        return Reflect.apply(target, original === undefined ? self : original, args);
      }
    });
    masked.set(maskedToString, nativeToString);
    Object.defineProperty(Function.prototype, 'toString', { value: maskedToString, writable: true, configurable: true, enumerable: false });

    function disguise(fn, original, name) {
      Object.defineProperty(fn, 'name', { value: name, configurable: true });
      Object.defineProperty(fn, 'length', { value: original.length, configurable: true });
      masked.set(fn, original);
      return fn;
    }

    function wrap(obj, name, make) {
      if (!obj) return;
      var d = Object.getOwnPropertyDescriptor(obj, name);
      if (!d || typeof d.value !== 'function') return;
      var fn = disguise(make(d.value), d.value, name);
      Object.defineProperty(obj, name, { value: fn, writable: d.writable, configurable: d.configurable, enumerable: d.enumerable });
    }

    function wrapGet(obj, name, make) {
      if (!obj) return;
      var d = Object.getOwnPropertyDescriptor(obj, name);
      if (!d || !d.get) return;
      var fn = disguise(make(d.get), d.get, 'get ' + name);
      Object.defineProperty(obj, name, { get: fn, set: d.set, configurable: d.configurable, enumerable: d.enumerable });
    }

    var zoneFmt = new NDTF('en-US', { timeZone: TZ, hourCycle: 'h23', year: 'numeric', month: 'numeric', day: 'numeric', hour: 'numeric', minute: 'numeric', second: 'numeric' });
    var nameFmt = new NDTF(LOC, { timeZone: TZ, timeZoneName: 'long' });
    var cache = new Map();

    function mk(y, mo, d, h, mi, s, ms) {
      var x = new ND(0);
      natives.setUTCFullYear.call(x, y, mo, d);
      natives.setUTCHours.call(x, h, mi, s, ms);
      return natives.getTime.call(x);
    }

    function offsetAt(ts) {
      if (ts !== ts) return NaN;
      if (ts > 8.64e15) ts = 8.64e15;
      if (ts < -8.64e15) ts = -8.64e15;
      var key = Math.floor(ts / 60000);
      var hit = cache.get(key);
      if (hit !== undefined) return hit;
      var secMs = Math.floor(ts / 1000) * 1000;
      var ps = zoneFmt.formatToParts(secMs);
      var o = {};
      for (var i = 0; i < ps.length; i++) o[ps[i].type] = parseInt(ps[i].value, 10);
      var off = (secMs - mk(o.year, o.month - 1, o.day, o.hour, o.minute, o.second, 0)) / 60000;
      if (cache.size > 500) cache.clear();
      cache.set(key, off);
      return off;
    }

    function tv(d) { return natives.getTime.call(d); }
    function localOf(v) { return v - offsetAt(v) * 60000; }

    function fromLocal(l) {
      if (l !== l) return NaN;
      var oB = offsetAt(l - DAY);
      var oA = offsetAt(l + DAY);
      var tB = l + oB * 60000;
      if (oB === oA) return tB;
      var tA = l + oA * 60000;
      var okB = offsetAt(tB) === oB;
      var okA = offsetAt(tA) === oA;
      if (okB && okA) return Math.min(tB, tA);
      if (okA) return tA;
      return tB;
    }

    var getters = {
      getFullYear: 'getUTCFullYear', getMonth: 'getUTCMonth', getDate: 'getUTCDate', getDay: 'getUTCDay',
      getHours: 'getUTCHours', getMinutes: 'getUTCMinutes', getSeconds: 'getUTCSeconds', getMilliseconds: 'getUTCMilliseconds'
    };
    Object.keys(getters).forEach(function (n) {
      var u = natives[getters[n]];
      def(DP, n, function () {
        var v = tv(this);
        if (v !== v) return NaN;
        return u.call(new ND(localOf(v)));
      }, 0);
    });

    def(DP, 'getYear', function () {
      var v = tv(this);
      if (v !== v) return NaN;
      return natives.getUTCFullYear.call(new ND(localOf(v))) - 1900;
    }, 0);

    def(DP, 'getTimezoneOffset', function () {
      var v = tv(this);
      return v !== v ? NaN : offsetAt(v);
    }, 0);

    var setters = {
      setMilliseconds: ['setUTCMilliseconds', 1], setSeconds: ['setUTCSeconds', 2], setMinutes: ['setUTCMinutes', 3],
      setHours: ['setUTCHours', 4], setDate: ['setUTCDate', 1], setMonth: ['setUTCMonth', 2], setFullYear: ['setUTCFullYear', 3]
    };
    Object.keys(setters).forEach(function (n) {
      var u = natives[setters[n][0]];
      def(DP, n, function () {
        var v = tv(this);
        var l = v !== v ? (n === 'setFullYear' ? 0 : NaN) : localOf(v);
        var x = new ND(l);
        u.apply(x, arguments);
        return natives.setTime.call(this, fromLocal(tv(x)));
      }, setters[n][1]);
    });

    function p2(n) { return (n < 10 ? '0' : '') + n; }
    function yearStr(y) {
      var s = String(Math.abs(y));
      while (s.length < 4) s = '0' + s;
      return (y < 0 ? '-' : '') + s;
    }
    function parts(v) {
      var x = new ND(localOf(v));
      return {
        y: natives.getUTCFullYear.call(x), mo: natives.getUTCMonth.call(x), d: natives.getUTCDate.call(x), wd: natives.getUTCDay.call(x),
        h: natives.getUTCHours.call(x), mi: natives.getUTCMinutes.call(x), s: natives.getUTCSeconds.call(x)
      };
    }
    function tzName(v) {
      var ps = nameFmt.formatToParts(v);
      for (var i = 0; i < ps.length; i++) if (ps[i].type === 'timeZoneName') return ps[i].value;
      return TZ;
    }
    function gmt(v) {
      var off = -offsetAt(v);
      var a = Math.abs(off);
      return 'GMT' + (off < 0 ? '-' : '+') + p2(Math.floor(a / 60)) + p2(Math.floor(a % 60));
    }
    function dateStr(P) { return DAYS[P.wd] + ' ' + MONTHS[P.mo] + ' ' + p2(P.d) + ' ' + yearStr(P.y); }
    function timeStr(P, v) { return p2(P.h) + ':' + p2(P.mi) + ':' + p2(P.s) + ' ' + gmt(v) + ' (' + tzName(v) + ')'; }

    def(DP, 'toString', function () {
      var v = tv(this);
      if (v !== v) return 'Invalid Date';
      var P = parts(v);
      return dateStr(P) + ' ' + timeStr(P, v);
    }, 0);
    def(DP, 'toDateString', function () {
      var v = tv(this);
      return v !== v ? 'Invalid Date' : dateStr(parts(v));
    }, 0);
    def(DP, 'toTimeString', function () {
      var v = tv(this);
      return v !== v ? 'Invalid Date' : timeStr(parts(v), v);
    }, 0);

    ['toLocaleString', 'toLocaleDateString', 'toLocaleTimeString'].forEach(function (n) {
      var u = natives[n];
      def(DP, n, function (locales, options) {
        var o = Object.assign({}, options);
        if (o.timeZone === undefined) o.timeZone = TZ;
        return u.call(this, locales === undefined ? LOC : locales, o);
      }, 0);
    });

    function DTF(locales, options) {
      var o = Object.assign({}, options);
      if (o.timeZone === undefined) o.timeZone = TZ;
      return new NDTF(locales === undefined ? LOC : locales, o);
    }
    masked.set(DTF, NDTF);
    DTF.prototype = NDTF.prototype;
    Object.defineProperty(DTF, 'name', { value: 'DateTimeFormat', configurable: true });
    Object.defineProperty(DTF, 'length', { value: 0, configurable: true });
    Object.defineProperty(DTF, 'supportedLocalesOf', { value: NDTF.supportedLocalesOf, writable: true, configurable: true, enumerable: false });
    Object.defineProperty(NDTF.prototype, 'constructor', { value: DTF, writable: true, configurable: true });
    Object.defineProperty(Intl, 'DateTimeFormat', { value: DTF, writable: true, configurable: true, enumerable: false });

    ['NumberFormat', 'Collator', 'PluralRules', 'RelativeTimeFormat', 'ListFormat', 'Segmenter', 'DisplayNames'].forEach(function (name) {
      var C = Intl[name];
      if (!C) return;
      var P = new Proxy(C, {
        construct: function (target, args, newTarget) {
          return Reflect.construct(target, args[0] === undefined ? [LOC].concat(Array.prototype.slice.call(args, 1)) : args, newTarget);
        },
        apply: function (target, self, args) {
          return Reflect.apply(target, self, args[0] === undefined ? [LOC].concat(Array.prototype.slice.call(args, 1)) : args);
        }
      });
      masked.set(P, C);
      Object.defineProperty(C.prototype, 'constructor', { value: P, writable: true, configurable: true });
      Object.defineProperty(Intl, name, { value: P, writable: true, configurable: true, enumerable: false });
    });

    [[Number.prototype, 'toLocaleString', 0], [String.prototype, 'localeCompare', 1], [String.prototype, 'toLocaleUpperCase', 0],
      [String.prototype, 'toLocaleLowerCase', 0], [typeof BigInt !== 'undefined' ? BigInt.prototype : null, 'toLocaleString', 0]
    ].forEach(function (e) {
      if (!e[0]) return;
      var u = e[0][e[1]];
      var at = e[2];
      def(e[0], e[1], function () {
        var args = Array.prototype.slice.call(arguments);
        if (args[at] === undefined) {
          while (args.length < at) args.push(undefined);
          args[at] = LOC;
        }
        return u.apply(this, args);
      }, u.length);
    });

    var zoneRe = /\b(?:gmt|utc|ut|[ecmp][sd]t)\b/i;
    var offRe = /\d:\d{2}(?::\d{2}(?:\.\d+)?)?\s*(?:z|[+-]\d{2}(?::?\d{2})?)\s*(?:\([^)]*\))?$/i;
    var dateOnlyRe = /^[+-]?\d{4,6}(?:-\d{2}(?:-\d{2})?)?$/;

    function parseAdj(s) {
      var v = nParse.call(ND, s);
      if (v !== v) return v;
      var str = String(s).trim();
      if (dateOnlyRe.test(str) || zoneRe.test(str) || offRe.test(str)) return v;
      var l = nParse.call(ND, /^\d{4}-\d\d-\d\dT/.test(str) ? str + 'Z' : str + ' UTC');
      if (l !== l) return v;
      return fromLocal(l);
    }

    def(ND, 'parse', function (s) { return parseAdj(s); }, 1);

    var PD = new Proxy(ND, {
      construct: function (target, args, newTarget) {
        if (args.length >= 2) return Reflect.construct(target, [fromLocal(nUTC.apply(ND, args))], newTarget);
        if (args.length === 1 && typeof args[0] === 'string') return Reflect.construct(target, [parseAdj(args[0])], newTarget);
        return Reflect.construct(target, args, newTarget);
      },
      apply: function () { return DP.toString.call(new ND()); }
    });
    masked.set(PD, ND);
    Object.defineProperty(DP, 'constructor', { value: PD, writable: true, configurable: true });
    Object.defineProperty(globalThis, 'Date', { value: PD, writable: true, configurable: true, enumerable: false });

    if (typeof Temporal !== 'undefined' && Temporal.Now) (function () {
      try {
        var now = Temporal.Now;
        if (typeof now.timeZoneId === 'function') def(now, 'timeZoneId', function () { return TZ; }, 0);
        ['zonedDateTimeISO', 'plainDateTimeISO', 'plainDateISO', 'plainTimeISO'].forEach(function (n) {
          var u = now[n];
          if (typeof u !== 'function') return;
          def(now, n, function (tz) { return u.call(this, tz === undefined ? TZ : tz); }, 0);
        });
      } catch (e) {}
    })();

    if (NAVP) {
      var langs = Object.freeze(LANGS.slice());
      Object.defineProperty(NAVP, 'language', { get: function () { return LANGS[0]; }, configurable: true, enumerable: true });
      Object.defineProperty(NAVP, 'languages', { get: function () { return langs; }, configurable: true, enumerable: true });
    }

    var SEED = CFG.seed >>> 0;
    var DESKTOP = CFG.desktop;
    var OPT = CFG.opt;

    function hash(a, b) {
      var x = (a ^ Math.imul(b + 1, 0x9e3779b1)) >>> 0;
      x = Math.imul(x ^ (x >>> 16), 0x85ebca6b) >>> 0;
      x = Math.imul(x ^ (x >>> 13), 0xc2b2ae35) >>> 0;
      return (x ^ (x >>> 16)) >>> 0;
    }

    var TIERS = [
      { adreno: [619], mali: [57, 68], cores: [6, 8], mem: [4] },
      { adreno: [630, 640, 650], mali: [72, 76, 77, 78], cores: [8], mem: [4, 8] },
      { adreno: [660, 730, 740], mali: [710, 715], cores: [8], mem: [8] }
    ];
    var TIER = TIERS[hash(SEED, 1) % TIERS.length];
    var CORES = TIER.cores[hash(SEED, 2) % TIER.cores.length];
    var MEMORY = TIER.mem[hash(SEED, 13) % TIER.mem.length];
    if (NAVP && OPT.hardware) {
      wrapGet(NAVP, 'hardwareConcurrency', function () { return function () { return CORES; }; });
      wrapGet(NAVP, 'deviceMemory', function () { return function () { return MEMORY; }; });
    }
    if (NAVP && OPT.dnt) {
      wrapGet(NAVP, 'doNotTrack', function () { return function () { return '1'; }; });
    }

    if (NAVP && typeof NavigatorUAData !== 'undefined' && navigator.userAgentData) {
      var realUAD = navigator.userAgentData;
      var nativeHigh = NavigatorUAData.prototype.getHighEntropyValues;
      var fixBrands = function (list) {
        return list.map(function (b) {
          return b.brand === 'Android WebView' ? { brand: 'Google Chrome', version: b.version } : b;
        });
      };
      var uadBrands = Object.freeze(fixBrands(realUAD.brands).map(function (b) { return Object.freeze(b); }));
      var uadMobile = !DESKTOP && realUAD.mobile;
      var uadPlatform = DESKTOP ? 'Linux' : realUAD.platform;
      var uad = Object.create(NavigatorUAData.prototype);
      var uadHigh = disguise(function getHighEntropyValues(hints) {
        return nativeHigh.call(realUAD, hints).then(function (v) {
          if (v.brands) v.brands = fixBrands(v.brands);
          if (v.fullVersionList) v.fullVersionList = fixBrands(v.fullVersionList);
          v.mobile = uadMobile;
          v.platform = uadPlatform;
          if (DESKTOP) v.model = '';
          return v;
        });
      }, nativeHigh, 'getHighEntropyValues');
      var uadJson = disguise(function toJSON() {
        return { brands: uadBrands.slice(), mobile: uadMobile, platform: uadPlatform };
      }, NavigatorUAData.prototype.toJSON, 'toJSON');
      Object.defineProperty(uad, 'brands', { value: uadBrands, enumerable: true });
      Object.defineProperty(uad, 'mobile', { value: uadMobile, enumerable: true });
      Object.defineProperty(uad, 'platform', { value: uadPlatform, enumerable: true });
      Object.defineProperty(uad, 'getHighEntropyValues', { value: uadHigh });
      Object.defineProperty(uad, 'toJSON', { value: uadJson });
      wrapGet(NAVP, 'userAgentData', function () { return function () { return uad; }; });
    }

    if (OPT.canvas) (function () {
      var STEP = 53;

      function noisePixels(data) {
        var count = data.length >>> 2;
        for (var p = SEED % STEP; p < count; p += STEP) {
          var i = p << 2;
          if (data[i + 3] === 0) continue;
          var r = hash(SEED, p);
          var c = i + r % 3;
          data[c] = data[c] + ((r & 4) ? 1 : -1);
        }
      }

      var nGetImageData = typeof CanvasRenderingContext2D !== 'undefined' ? CanvasRenderingContext2D.prototype.getImageData : null;

      function noisyCopy(canvas) {
        var w = canvas.width;
        var h = canvas.height;
        if (!w || !h) return canvas;
        var copy = document.createElement('canvas');
        copy.width = w;
        copy.height = h;
        var ctx = copy.getContext('2d');
        ctx.drawImage(canvas, 0, 0);
        var img = nGetImageData.call(ctx, 0, 0, w, h);
        noisePixels(img.data);
        ctx.putImageData(img, 0, 0);
        return copy;
      }

      function noisyCanvas(canvas) {
        try { return noisyCopy(canvas); } catch (e) { return canvas; }
      }

      if (nGetImageData) {
        wrap(CanvasRenderingContext2D.prototype, 'getImageData', function (orig) {
          return function getImageData() {
            var img = orig.apply(this, arguments);
            noisePixels(img.data);
            return img;
          };
        });
      }
      if (typeof HTMLCanvasElement !== 'undefined') {
        wrap(HTMLCanvasElement.prototype, 'toDataURL', function (orig) {
          return function toDataURL() { return orig.apply(noisyCanvas(this), arguments); };
        });
        wrap(HTMLCanvasElement.prototype, 'toBlob', function (orig) {
          return function toBlob() { return orig.apply(noisyCanvas(this), arguments); };
        });
      }
    })();

    if (OPT.hardware) (function () {
      var ADRENO = TIER.adreno[hash(SEED, 3) % TIER.adreno.length];
      var MALI = TIER.mali[hash(SEED, 4) % TIER.mali.length];
      function gpuName(text) {
        return text
          .replace(/(Adreno \(TM\) )\d+/, function (m, a) { return a + ADRENO; })
          .replace(/(Mali-G)\d+/, function (m, a) { return a + MALI; });
      }
      [typeof WebGLRenderingContext !== 'undefined' ? WebGLRenderingContext : null,
        typeof WebGL2RenderingContext !== 'undefined' ? WebGL2RenderingContext : null].forEach(function (ctor) {
        if (!ctor) return;
        wrap(ctor.prototype, 'getParameter', function (orig) {
          return function getParameter(pname) {
            var v = orig.apply(this, arguments);
            return pname === 0x9246 && typeof v === 'string' ? gpuName(v) : v;
          };
        });
      });
    })();

    if (OPT.audio) (function () {
      function perturbAudio(arr, offset) {
        var first = (71 - offset % 71) % 71;
        for (var i = first; i < arr.length; i += 71) {
          arr[i] += (hash(SEED, offset + i) & 1 ? 1 : -1) * 1e-7;
        }
      }
      if (typeof AudioBuffer !== 'undefined') {
        var touched = new WeakSet();
        wrap(AudioBuffer.prototype, 'getChannelData', function (orig) {
          return function getChannelData() {
            var arr = orig.apply(this, arguments);
            if (!touched.has(arr.buffer)) {
              touched.add(arr.buffer);
              perturbAudio(arr, 0);
            }
            return arr;
          };
        });
        wrap(AudioBuffer.prototype, 'copyFromChannel', function (orig) {
          return function copyFromChannel(dest, channel, start) {
            orig.apply(this, arguments);
            perturbAudio(dest, start | 0);
          };
        });
      }
      if (typeof AnalyserNode !== 'undefined') {
        wrap(AnalyserNode.prototype, 'getFloatFrequencyData', function (orig) {
          return function getFloatFrequencyData(arr) {
            orig.apply(this, arguments);
            for (var i = 0; i < arr.length; i++) arr[i] += ((hash(SEED, i) % 2001) - 1000) / 1e6;
          };
        });
      }
    })();

    if (OPT.rects) (function () {
      var RX = ((hash(SEED, 5) % 5) - 2) / 64;
      var RY = ((hash(SEED, 6) % 5) - 2) / 64;
      var RW = ((hash(SEED, 7) % 5) - 2) / 64;
      var RH = ((hash(SEED, 8) % 5) - 2) / 64;
      function jitter(r) {
        return new DOMRect(r.x + RX, r.y + RY, r.width + RW, r.height + RH);
      }
      [typeof Element !== 'undefined' ? Element : null, typeof Range !== 'undefined' ? Range : null].forEach(function (ctor) {
        if (!ctor) return;
        wrap(ctor.prototype, 'getBoundingClientRect', function (orig) {
          return function getBoundingClientRect() { return jitter(orig.apply(this, arguments)); };
        });
        wrap(ctor.prototype, 'getClientRects', function (orig) {
          return function getClientRects() {
            var list = Array.prototype.map.call(orig.apply(this, arguments), jitter);
            Object.defineProperty(list, 'item', { value: function item(i) { return list[i] || null; } });
            return list;
          };
        });
      });
    })();

    if (OPT.webrtc === 'block') {
      ['RTCPeerConnection', 'webkitRTCPeerConnection'].forEach(function (n) {
        if (typeof globalThis[n] === 'undefined') return;
        Object.defineProperty(globalThis, n, { value: undefined, writable: true, configurable: true, enumerable: false });
      });
    }

    if (OPT.webrtc === 'filter' && typeof RTCPeerConnection !== 'undefined') (function () {
      var proto = RTCPeerConnection.prototype;
      var tAdd = EventTarget.prototype.addEventListener;
      var tRemove = EventTarget.prototype.removeEventListener;
      var guards = new WeakMap();
      var handlers = new WeakMap();
      function allowed(line) {
        var p = String(line).split(' ');
        return p[7] === 'relay' || (p[7] === 'host' && /\.local$/i.test(p[4]));
      }
      function guard(fn) {
        var w = guards.get(fn);
        if (!w) {
          w = function (e) {
            if (e.candidate && e.candidate.candidate && !allowed(e.candidate.candidate)) return undefined;
            return fn.apply(this, arguments);
          };
          guards.set(fn, w);
        }
        return w;
      }
      Object.defineProperty(proto, 'addEventListener', {
        value: disguise(function addEventListener(type, fn) {
          var args = Array.prototype.slice.call(arguments);
          if (type === 'icecandidate' && typeof fn === 'function') args[1] = guard(fn);
          return tAdd.apply(this, args);
        }, tAdd, 'addEventListener'),
        writable: true, configurable: true, enumerable: true
      });
      Object.defineProperty(proto, 'removeEventListener', {
        value: disguise(function removeEventListener(type, fn) {
          var args = Array.prototype.slice.call(arguments);
          if (type === 'icecandidate' && typeof fn === 'function' && guards.has(fn)) args[1] = guards.get(fn);
          return tRemove.apply(this, args);
        }, tRemove, 'removeEventListener'),
        writable: true, configurable: true, enumerable: true
      });
      var od = Object.getOwnPropertyDescriptor(proto, 'onicecandidate');
      if (od) {
        Object.defineProperty(proto, 'onicecandidate', {
          get: disguise(function () { return handlers.get(this) || null; }, od.get, 'get onicecandidate'),
          set: disguise(function (fn) {
            var old = handlers.get(this);
            if (old) tRemove.call(this, 'icecandidate', guard(old));
            if (typeof fn === 'function') {
              handlers.set(this, fn);
              tAdd.call(this, 'icecandidate', guard(fn));
            } else {
              handlers.delete(this);
            }
          }, od.set, 'set onicecandidate'),
          configurable: true, enumerable: true
        });
      }
      ['localDescription', 'currentLocalDescription', 'pendingLocalDescription'].forEach(function (n) {
        wrapGet(proto, n, function (get) {
          return function () {
            var d = get.call(this);
            if (!d) return d;
            var sdp = d.sdp.split('\r\n').filter(function (l) { return l.indexOf('a=candidate:') !== 0 || allowed(l.slice(2)); }).join('\r\n');
            return new RTCSessionDescription({ type: d.type, sdp: sdp });
          };
        });
      });
    })();

    if (CFG.orig) (function () {
      var ORIG = new URL(CFG.orig);
      function resolve(u) {
        return typeof u === 'string' || u instanceof URL ? new URL(String(u), ORIG).href : u;
      }
      Object.defineProperty(globalThis, 'location', { get: function () { return ORIG; }, configurable: true });
      if (typeof importScripts === 'function') {
        var nImport = importScripts;
        Object.defineProperty(globalThis, 'importScripts', {
          value: disguise(function importScripts() { return nImport.apply(this, Array.prototype.map.call(arguments, resolve)); }, nImport, 'importScripts'),
          writable: true, configurable: true, enumerable: false
        });
      }
      var nFetch = globalThis.fetch;
      Object.defineProperty(globalThis, 'fetch', {
        value: disguise(function fetch(input) {
          var args = Array.prototype.slice.call(arguments);
          args[0] = resolve(input);
          return nFetch.apply(this, args);
        }, nFetch, 'fetch'),
        writable: true, configurable: true, enumerable: true
      });
      if (typeof XMLHttpRequest !== 'undefined') {
        wrap(XMLHttpRequest.prototype, 'open', function (orig) {
          return function open(method, url) {
            var args = Array.prototype.slice.call(arguments);
            args[1] = resolve(url);
            return orig.apply(this, args);
          };
        });
      }
    })();

    if (OPT.worker && SRC) (function () {
      var NBlob = Blob;
      var NURL = URL;
      var base = CFG.orig || location.href;
      function blobOf(code) { return NURL.createObjectURL(new NBlob([code], { type: 'text/javascript' })); }
      function build(src, options) {
        var abs = new NURL(String(src), base).href;
        var wobj = Object.assign({}, CFG, { orig: abs });
        delete wobj.bridge;
        var wcfg = JSON.stringify(wobj);
        var pre = '(' + SRC + ')(' + wcfg + ',' + JSON.stringify(SRC) + ');';
        if (options && options.type === 'module') {
          return blobOf('import ' + JSON.stringify(blobOf(pre)) + ';import ' + JSON.stringify(abs) + ';');
        }
        return blobOf(pre + '\nimportScripts(' + JSON.stringify(abs) + ');');
      }
      ['Worker', 'SharedWorker'].forEach(function (name) {
        var C = globalThis[name];
        if (!C) return;
        var P = new Proxy(C, {
          construct: function (target, args, newTarget) {
            var wrapped;
            try {
              var options = args[1] !== null && typeof args[1] === 'object' ? args[1] : null;
              wrapped = [build(args[0], options)].concat(Array.prototype.slice.call(args, 1));
            } catch (e) {
              wrapped = null;
            }
            if (wrapped) {
              try { return Reflect.construct(target, wrapped, newTarget); } catch (e) {}
            }
            return Reflect.construct(target, args, newTarget);
          }
        });
        masked.set(P, C);
        Object.defineProperty(C.prototype, 'constructor', { value: P, writable: true, configurable: true });
        Object.defineProperty(globalThis, name, { value: P, writable: true, configurable: true, enumerable: false });
      });
    })();

    if (OPT.blockSw && typeof ServiceWorkerContainer !== 'undefined') (function () {
      var NPromise = Promise;
      wrap(ServiceWorkerContainer.prototype, 'register', function () {
        return function register() {
          return NPromise.reject(new DOMException('Failed to register a ServiceWorker: The user denied permission to use Service Worker.', 'SecurityError'));
        };
      });
      try {
        if (typeof navigator !== 'undefined' && navigator.serviceWorker && typeof navigator.serviceWorker.getRegistrations === 'function') {
          navigator.serviceWorker.getRegistrations().then(function (list) {
            list.forEach(function (r) { r.unregister(); });
          }, function () {});
        }
      } catch (e) {}
    })();

    if (CFG.bridge && typeof document !== 'undefined' && typeof HTMLAnchorElement !== 'undefined') (function () {
      var NAME = CFG.bridge;
      function keyOf(href) {
        if (href.slice(0, 5) !== 'data:') return href;
        var h = 0;
        for (var i = 0; i < href.length; i++) h = (Math.imul(h, 31) + href.charCodeAt(i)) | 0;
        return 'data:' + href.length + ':' + h;
      }
      function note(a) {
        try {
          var name = a.getAttribute('download');
          var href = a.href;
          if (name === null || !href) return;
          var bridge = globalThis[NAME];
          if (bridge && typeof bridge.hint === 'function') bridge.hint(keyOf(href), name);
        } catch (e) {}
      }
      wrap(HTMLElement.prototype, 'click', function (orig) {
        return function click() {
          if (this instanceof HTMLAnchorElement) note(this);
          return orig.apply(this, arguments);
        };
      });
      document.addEventListener('click', function (e) {
        var t = e.target;
        while (t && t.nodeType === 1 && !(t instanceof HTMLAnchorElement)) t = t.parentNode;
        if (t && t.nodeType === 1) note(t);
      }, true);
    })();

    if (DESKTOP && typeof document !== 'undefined' && window === window.top) (function () {
      var VIEWPORT = 'width=1280, minimum-scale=0.1, maximum-scale=5, user-scalable=yes';
      var ours = null;
      function fix() {
        if (!document.documentElement) return;
        var metas = document.querySelectorAll('meta[name="viewport" i]');
        var page = [];
        for (var i = 0; i < metas.length; i++) if (metas[i] !== ours) page.push(metas[i]);
        if (page.length === 0) {
          if (!ours) {
            ours = document.createElement('meta');
            ours.name = 'viewport';
            ours.content = VIEWPORT;
            (document.head || document.documentElement).appendChild(ours);
          }
          return;
        }
        if (ours) {
          if (ours.parentNode) ours.parentNode.removeChild(ours);
          ours = null;
        }
        for (var k = 0; k < page.length; k++) {
          if (page[k].getAttribute('content') !== VIEWPORT) page[k].setAttribute('content', VIEWPORT);
        }
      }
      new MutationObserver(function (records) {
        for (var i = 0; i < records.length; i++) {
          var r = records[i];
          if (r.type === 'attributes') {
            if (r.target.nodeName === 'META') return fix();
            continue;
          }
          for (var j = 0; j < r.addedNodes.length; j++) {
            if (r.addedNodes[j].nodeName === 'META' || r.addedNodes[j].nodeName === 'HEAD') return fix();
          }
        }
      }).observe(document, { childList: true, subtree: true, attributes: true, attributeFilter: ['content', 'name'] });
      fix();
    })();
  };
  core(CFG0, core.toString());
})();
