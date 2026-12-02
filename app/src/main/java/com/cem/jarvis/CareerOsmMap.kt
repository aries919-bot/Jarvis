package com.cem.jarvis

import java.util.Locale

/**
 * 0 TL bütçeli OpenStreetMap (OSM) tabanlı konum/il/ilçe iş haritası motoru.
 * - Ücretli harita SDK'sı ve konum izni (ACCESS_FINE_LOCATION) gerektirmez.
 * - Yalnızca il/ilçe merkez koordinatları üzerinden mevcut gerçek ilanları gruplar;
 *   sahte sokak adresi veya uydurma ilan koordinatı üretmez.
 * - OpenStreetMap veri ve karo attribution'ı © OpenStreetMap contributors (ODbL).
 */
data class OsmGeoPoint(
    val name: String,
    val lat: Double,
    val lon: Double,
    val isMalatyaDistrict: Boolean = false
)

data class OsmJobCluster(
    val location: OsmGeoPoint,
    val jobCount: Int,
    val sampleTitles: List<String>
)

object CareerOsmMapEngine {
    val malatyaCenter = OsmGeoPoint("Malatya", 38.3552, 38.3095, isMalatyaDistrict = false)

    val knownLocations: List<OsmGeoPoint> = listOf(
        malatyaCenter,
        OsmGeoPoint("Battalgazi", 38.4233, 38.3661, isMalatyaDistrict = true),
        OsmGeoPoint("Yeşilyurt", 38.2966, 38.2484, isMalatyaDistrict = true),
        OsmGeoPoint("Akçadağ", 38.3408, 37.9681, isMalatyaDistrict = true),
        OsmGeoPoint("Arapgir", 39.0422, 38.4947, isMalatyaDistrict = true),
        OsmGeoPoint("Arguvan", 38.7794, 38.2625, isMalatyaDistrict = true),
        OsmGeoPoint("Darende", 38.5458, 37.5086, isMalatyaDistrict = true),
        OsmGeoPoint("Doğanşehir", 38.0956, 37.8781, isMalatyaDistrict = true),
        OsmGeoPoint("Doğanyol", 38.3036, 39.0358, isMalatyaDistrict = true),
        OsmGeoPoint("Hekimhan", 38.8172, 37.9267, isMalatyaDistrict = true),
        OsmGeoPoint("Kale", 38.4044, 38.7789, isMalatyaDistrict = true),
        OsmGeoPoint("Kuluncak", 38.8819, 37.6564, isMalatyaDistrict = true),
        OsmGeoPoint("Pütürge", 38.1981, 38.8692, isMalatyaDistrict = true),
        OsmGeoPoint("Yazıhan", 38.5944, 38.1886, isMalatyaDistrict = true),
        OsmGeoPoint("İstanbul", 41.0082, 28.9784),
        OsmGeoPoint("Ankara", 39.9334, 32.8597),
        OsmGeoPoint("İzmir", 38.4237, 27.1428),
        OsmGeoPoint("Bursa", 40.1885, 29.0610),
        OsmGeoPoint("Antalya", 36.8969, 30.7133),
        OsmGeoPoint("Adana", 37.0000, 35.3213),
        OsmGeoPoint("Konya", 37.8746, 32.4932),
        OsmGeoPoint("Gaziantep", 37.0662, 37.3833),
        OsmGeoPoint("Şanlıurfa", 37.1591, 38.7969),
        OsmGeoPoint("Kocaeli", 40.8533, 29.8815),
        OsmGeoPoint("Mersin", 36.8121, 34.6415),
        OsmGeoPoint("Diyarbakır", 37.9144, 40.2306),
        OsmGeoPoint("Kayseri", 38.7312, 35.4787),
        OsmGeoPoint("Eskişehir", 39.7767, 30.5206),
        OsmGeoPoint("Samsun", 41.2867, 36.3300),
        OsmGeoPoint("Trabzon", 41.0027, 39.7168),
        OsmGeoPoint("Elazığ", 38.6810, 39.2264),
        OsmGeoPoint("Adıyaman", 37.7648, 38.2786),
        OsmGeoPoint("Kahramanmaraş", 37.5858, 36.9371),
        OsmGeoPoint("Sivas", 39.7477, 37.0179),
        OsmGeoPoint("Erzurum", 39.9000, 41.2700),
        OsmGeoPoint("Van", 38.5012, 43.3730),
        OsmGeoPoint("Denizli", 37.7765, 29.0864),
        OsmGeoPoint("Sakarya", 40.7569, 30.3783),
        OsmGeoPoint("Manisa", 38.6191, 27.4289),
        OsmGeoPoint("Tekirdağ", 40.9833, 27.5167),
        OsmGeoPoint("Hatay", 36.2023, 36.1613)
    )

    fun resolvePrimaryLocation(title: String, snippet: String, url: String): OsmGeoPoint? {
        val district = CareerCityFilter.extractMalatyaDistrictOrNull(title, snippet, url)
        if (district != null) {
            knownLocations.firstOrNull { it.name.equals(district, ignoreCase = true) }?.let { return it }
        }
        val province = CareerCityFilter.extractCityOrNull(title, snippet, url) ?: return null
        return knownLocations.firstOrNull { it.name.equals(province, ignoreCase = true) }
    }

    data class ClusterSummary(
        val clusters: List<OsmJobCluster>,
        val unmappedNationalCount: Int
    )

    fun buildLocationClusters(
        hits: List<Net.Hit>,
        nowMillis: Long = System.currentTimeMillis()
    ): ClusterSummary {
        val grouped = LinkedHashMap<String, Triple<OsmGeoPoint, Int, MutableList<String>>>()
        var unmapped = 0
        hits.forEach { hit ->
            if (!CareerContentClassifier.classify(hit.title, hit.snippet, hit.url).isJobListing) return@forEach
            if (CareerDateRules.isExpired(hit.title, hit.snippet, nowMillis)) return@forEach
            val loc = resolvePrimaryLocation(hit.title, hit.snippet, hit.url)
            if (loc == null) {
                unmapped++
            } else {
                val cur = grouped[loc.name]
                if (cur == null) {
                    grouped[loc.name] = Triple(loc, 1, mutableListOf(hit.title))
                } else {
                    if (cur.third.size < 3) cur.third += hit.title
                    grouped[loc.name] = cur.copy(second = cur.second + 1)
                }
            }
        }
        val list = grouped.values.map { (point, count, titles) ->
            OsmJobCluster(point, count, titles)
        }.sortedByDescending { it.jobCount }
        return ClusterSummary(list, unmapped)
    }

    private fun escapeJs(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"").replace("<", "\\u003c").replace(">", "\\u003e")

    /**
     * Saf JS + HTML5 Canvas OpenStreetMap slippy tile görüntüleyici (harici CDN/JS kütüphanesi gerektirmez).
     */
    fun buildOsmHtml(
        clusters: List<OsmJobCluster>,
        focusMalatya: Boolean,
        isDarkTheme: Boolean
    ): String {
        val centerLat = if (focusMalatya) 38.42 else 39.05
        val centerLon = if (focusMalatya) 38.22 else 35.10
        val initZoom = if (focusMalatya) 9 else 6
        val markersJson = clusters.joinToString(",", "[", "]") { c ->
            """{"name":"${escapeJs(c.location.name)}","lat":${c.location.lat},"lon":${c.location.lon},"count":${c.jobCount},"sample":"${escapeJs(c.sampleTitles.firstOrNull().orEmpty())}"}"""
        }
        val bgHex = if (isDarkTheme) "#12151f" else "#f3f5fa"
        val fgHex = if (isDarkTheme) "#f1f3f9" else "#1a1f2c"
        val pinFill = "#7c5cff"
        return """
            <!doctype html>
            <html lang="tr">
            <head>
              <meta charset="utf-8"/>
              <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no"/>
              <style>
                html,body{margin:0;padding:0;width:100%;height:100%;overflow:hidden;background:$bgHex;color:$fgHex;font-family:sans-serif;}
                #map{width:100%;height:100%;display:block;touch-action:none;}
                #hud{position:fixed;top:8px;left:8px;right:8px;display:flex;justify-content:space-between;align-items:center;pointer-events:none;}
                .badge{pointer-events:auto;background:rgba(16,20,30,0.82);color:#fff;padding:6px 10px;border-radius:10px;font-size:12px;}
                .controls{pointer-events:auto;display:flex;gap:6px;}
                button.zbtn{width:38px;height:38px;border:0;border-radius:10px;background:rgba(16,20,30,0.86);color:#fff;font-size:18px;font-weight:bold;}
                #attr{position:fixed;bottom:6px;right:8px;background:rgba(16,20,30,0.75);color:#ddd;padding:3px 7px;border-radius:6px;font-size:10px;}
              </style>
            </head>
            <body>
              <canvas id="map"></canvas>
              <div id="hud">
                <div class="badge" id="infoLabel">Pim seçerek o konumda ara</div>
                <div class="controls">
                  <button class="zbtn" onclick="zoomBy(1)">+</button>
                  <button class="zbtn" onclick="zoomBy(-1)">−</button>
                </div>
              </div>
              <div id="attr">© OpenStreetMap contributors</div>
              <script>
                const canvas = document.getElementById('map');
                const ctx = canvas.getContext('2d');
                const info = document.getElementById('infoLabel');
                const markers = $markersJson;
                let zoom = $initZoom;
                let cLat = $centerLat;
                let cLon = $centerLon;
                const tiles = {};
                const tileSize = 256;
                let tileLoadedCount = 0;
                let tileFailedCount = 0;

                function lon2x(lon, z) { return (lon + 180) / 360 * Math.pow(2, z) * tileSize; }
                function lat2y(lat, z) {
                  const r = lat * Math.PI / 180;
                  return (1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2 * Math.pow(2, z) * tileSize;
                }
                function x2lon(x, z) { return x / (Math.pow(2, z) * tileSize) * 360 - 180; }
                function y2lat(y, z) {
                  const n = Math.PI - 2 * Math.PI * y / (Math.pow(2, z) * tileSize);
                  return 180 / Math.PI * Math.atan(0.5 * (Math.exp(n) - Math.exp(-n)));
                }
                function resize() {
                  const dpr = window.devicePixelRatio || 1;
                  canvas.width = window.innerWidth * dpr;
                  canvas.height = window.innerHeight * dpr;
                  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
                  draw();
                }
                function loadTile(z, tx, ty) {
                  const maxT = Math.pow(2, z);
                  if (tx < 0 || ty < 0 || tx >= maxT || ty >= maxT) return null;
                  const key = z + '/' + tx + '/' + ty;
                  if (!tiles[key]) {
                    const img = new Image();
                    img.crossOrigin = 'anonymous';
                    img.onload = () => {
                      tileLoadedCount++;
                      if (tileLoadedCount === 1 && info.textContent.indexOf('çevrimdışı') !== -1) {
                        info.textContent = 'Pim seçerek o konumda ara';
                      }
                      draw();
                    };
                    img.onerror = () => {
                      img.failed = true;
                      tileFailedCount++;
                      if (tileLoadedCount === 0 && tileFailedCount >= 4) {
                        info.textContent = 'Harita karoları çevrimdışı · Konum pimleri aktif';
                      }
                    };
                    img.src = 'https://tile.openstreetmap.org/' + key + '.png';
                    tiles[key] = img;
                  }
                  return tiles[key];
                }
                function draw() {
                  const w = window.innerWidth, h = window.innerHeight;
                  ctx.fillStyle = '$bgHex';
                  ctx.fillRect(0, 0, w, h);
                  const cx = lon2x(cLon, zoom), cy = lat2y(cLat, zoom);
                  const x0 = cx - w / 2, y0 = cy - h / 2;
                  const minTx = Math.floor(x0 / tileSize), maxTx = Math.floor((x0 + w) / tileSize);
                  const minTy = Math.floor(y0 / tileSize), maxTy = Math.floor((y0 + h) / tileSize);
                  for (let tx = minTx; tx <= maxTx; tx++) {
                    for (let ty = minTy; ty <= maxTy; ty++) {
                      const img = loadTile(zoom, tx, ty);
                      const px = tx * tileSize - x0, py = ty * tileSize - y0;
                      if (img && img.complete && !img.failed && img.naturalWidth > 0) {
                        ctx.drawImage(img, px, py, tileSize, tileSize);
                      } else {
                        ctx.strokeStyle = 'rgba(128,140,170,0.18)';
                        ctx.strokeRect(px, py, tileSize, tileSize);
                      }
                    }
                  }
                  markers.forEach(m => {
                    const mx = lon2x(m.lon, zoom) - x0;
                    const my = lat2y(m.lat, zoom) - y0;
                    m._sx = mx; m._sy = my;
                    if (mx < -30 || my < -30 || mx > w + 30 || my > h + 30) return;
                    ctx.beginPath();
                    ctx.arc(mx, my, 16, 0, Math.PI * 2);
                    ctx.fillStyle = '$pinFill';
                    ctx.fill();
                    ctx.lineWidth = 2.5;
                    ctx.strokeStyle = '#ffffff';
                    ctx.stroke();
                    ctx.fillStyle = '#ffffff';
                    ctx.font = 'bold 12px sans-serif';
                    ctx.textAlign = 'center';
                    ctx.textBaseline = 'middle';
                    ctx.fillText(String(m.count), mx, my);
                    ctx.fillStyle = 'rgba(15,18,28,0.82)';
                    const tw = ctx.measureText(m.name).width + 10;
                    ctx.fillRect(mx - tw / 2, my + 18, tw, 17);
                    ctx.fillStyle = '#ffffff';
                    ctx.font = '11px sans-serif';
                    ctx.fillText(m.name, mx, my + 26.5);
                  });
                }
                function zoomBy(dz) {
                  zoom = Math.max(5, Math.min(13, zoom + dz));
                  draw();
                }
                let dragging = false, lx = 0, ly = 0, downX = 0, downY = 0;
                canvas.addEventListener('pointerdown', e => {
                  dragging = true; lx = downX = e.clientX; ly = downY = e.clientY;
                });
                canvas.addEventListener('pointermove', e => {
                  if (!dragging) return;
                  const dx = e.clientX - lx, dy = e.clientY - ly;
                  lx = e.clientX; ly = e.clientY;
                  cLon = x2lon(lon2x(cLon, zoom) - dx, zoom);
                  cLat = y2lat(lat2y(cLat, zoom) - dy, zoom);
                  draw();
                });
                canvas.addEventListener('pointerup', e => {
                  if (!dragging) return;
                  dragging = false;
                  const moved = Math.hypot(e.clientX - downX, e.clientY - downY);
                  if (moved < 10) {
                    const hit = markers.find(m => Math.hypot((m._sx || -999) - e.clientX, (m._sy || -999) - e.clientY) <= 24);
                    if (hit) {
                      info.textContent = hit.name + ' · ' + hit.count + ' ilan';
                      if (window.AriesMapBridge && window.AriesMapBridge.selectLocation) {
                        window.AriesMapBridge.selectLocation(hit.name);
                      }
                    }
                  }
                });
                window.addEventListener('resize', resize);
                resize();
              </script>
            </body>
            </html>
        """.trimIndent()
    }
}
