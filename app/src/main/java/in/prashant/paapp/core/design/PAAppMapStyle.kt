package `in`.prashant.paapp.core.design

/**
 * Configurable OpenStreetMap-compatible vector tile source.
 * Omits optional OpenFreeMap branding per https://openfreemap.org license terms while retaining
 * required OpenMapTiles and OpenStreetMap contributors attribution linking to copyright terms.
 */
data class MapTileSourceConfig(
    val id: String = "openfreemap",
    val tileJsonUrl: String = "https://tiles.openfreemap.org/planet",
    val attributionText: String = "© OpenMapTiles · © OpenStreetMap contributors",
    val attributionUrl: String = "https://www.openstreetmap.org/copyright",
)

/**
 * Generates custom PA-App MapLibre Style JSON documents in Light and Dark variants.
 * Renders authentic street, block, park, water, and flat building geometry in PA-App's
 * muted editorial palette without third-party POIs, traffic, 3D extrusions, or text clutter.
 */
object PAAppMapStyle {

    const val USER_LOCATION_SOURCE_ID = "pa_user_location_source"
    const val USER_ACCURACY_LAYER_ID = "pa_user_accuracy_layer"
    const val USER_HALO_LAYER_ID = "pa_user_halo_layer"
    const val USER_COLLAR_LAYER_ID = "pa_user_collar_layer"
    const val USER_DOT_LAYER_ID = "pa_user_dot_layer"
    const val TRAVEL_ROUTES_SOURCE_ID = "pa_travel_routes_source"
    const val TRAVEL_ROUTES_CASING_LAYER_ID = "pa_travel_routes_casing_layer"
    const val TRAVEL_ROUTES_LINE_LAYER_ID = "pa_travel_routes_line_layer"

    private data class StylePalette(
        val background: String,
        val landuseBlock: String,
        val parkFill: String,
        val meadowFill: String,
        val woodFill: String,
        val waterFill: String,
        val buildingFill: String,
        val buildingOutline: String,
        val pathLine: String,
        val minorCasing: String,
        val minorFill: String,
        val secondaryCasing: String,
        val secondaryFill: String,
        val majorCasing: String,
        val majorFill: String,
        val motorwayCasing: String,
        val motorwayFill: String,
        val boundaryLine: String,
    )

    private val lightPalette = StylePalette(
        background = "#F8F5EC",
        landuseBlock = "#F0EADF",
        parkFill = "#D1E6D8",
        meadowFill = "#E0F0B8",
        woodFill = "#C5DED1",
        waterFill = "#BFDCD7",
        buildingFill = "#EAE2D2",
        buildingOutline = "#DDD3BF",
        pathLine = "#DDD5C3",
        minorCasing = "#E3DAC7",
        minorFill = "#FFFFFF",
        secondaryCasing = "#D7CEB9",
        secondaryFill = "#FFFDF8",
        majorCasing = "#D9A87E",
        majorFill = "#F5C79E",
        motorwayCasing = "#CC9064",
        motorwayFill = "#F2B485",
        boundaryLine = "#CFC7B4",
    )

    private val darkPalette = StylePalette(
        background = "#122826",
        landuseBlock = "#16302D",
        parkFill = "#1B3C39",
        meadowFill = "#213825",
        woodFill = "#193933",
        waterFill = "#0C232A",
        buildingFill = "#1D3835",
        buildingOutline = "#274743",
        pathLine = "#264642",
        minorCasing = "#0E1F1D",
        minorFill = "#2D4F4C",
        secondaryCasing = "#0C1B19",
        secondaryFill = "#38605C",
        majorCasing = "#1B1210",
        majorFill = "#785041",
        motorwayCasing = "#19100E",
        motorwayFill = "#8D5E4C",
        boundaryLine = "#2A4D48",
    )

    fun buildStyleJson(
        dark: Boolean,
        sourceConfig: MapTileSourceConfig = MapTileSourceConfig(),
    ): String {
        val p = if (dark) darkPalette else lightPalette
        return """
        {
          "version": 8,
          "name": "PA-App Illustrated Street Map",
          "sources": {
            "${sourceConfig.id}": {
              "type": "vector",
              "url": "${sourceConfig.tileJsonUrl}"
            }
          },
          "layers": [
            {
              "id": "background",
              "type": "background",
              "paint": {
                "background-color": "${p.background}"
              }
            },
            {
              "id": "landuse-block",
              "type": "fill",
              "source": "${sourceConfig.id}",
              "source-layer": "landuse",
              "filter": ["match", ["get", "class"], ["residential", "commercial", "industrial", "hospital", "school", "retail"], true, false],
              "paint": {
                "fill-color": "${p.landuseBlock}",
                "fill-opacity": 0.55
              }
            },
            {
              "id": "landcover-grass",
              "type": "fill",
              "source": "${sourceConfig.id}",
              "source-layer": "landcover",
              "filter": ["match", ["get", "class"], ["grass", "farmland", "wetland"], true, false],
              "paint": {
                "fill-color": "${p.meadowFill}",
                "fill-opacity": 0.55
              }
            },
            {
              "id": "landcover-wood",
              "type": "fill",
              "source": "${sourceConfig.id}",
              "source-layer": "landcover",
              "filter": ["==", ["get", "class"], "wood"],
              "paint": {
                "fill-color": "${p.woodFill}",
                "fill-opacity": 0.65
              }
            },
            {
              "id": "park",
              "type": "fill",
              "source": "${sourceConfig.id}",
              "source-layer": "park",
              "paint": {
                "fill-color": "${p.parkFill}",
                "fill-opacity": 0.72
              }
            },
            {
              "id": "water",
              "type": "fill",
              "source": "${sourceConfig.id}",
              "source-layer": "water",
              "paint": {
                "fill-color": "${p.waterFill}"
              }
            },
            {
              "id": "waterway",
              "type": "line",
              "source": "${sourceConfig.id}",
              "source-layer": "waterway",
              "layout": {
                "line-cap": "round",
                "line-join": "round"
              },
              "paint": {
                "line-color": "${p.waterFill}",
                "line-width": ["interpolate", ["linear"], ["zoom"], 10, 1.0, 16, 4.0]
              }
            },
            {
              "id": "building-footprint",
              "type": "fill",
              "source": "${sourceConfig.id}",
              "source-layer": "building",
              "minzoom": 14.5,
              "paint": {
                "fill-color": "${p.buildingFill}",
                "fill-outline-color": "${p.buildingOutline}",
                "fill-opacity": ["interpolate", ["linear"], ["zoom"], 14.5, 0.0, 15.5, 0.78]
              }
            },
            {
              "id": "road-path",
              "type": "line",
              "source": "${sourceConfig.id}",
              "source-layer": "transportation",
              "filter": ["match", ["get", "class"], ["path", "track"], true, false],
              "layout": {
                "line-cap": "round",
                "line-join": "round"
              },
              "paint": {
                "line-color": "${p.pathLine}",
                "line-width": ["interpolate", ["linear"], ["zoom"], 13, 0.8, 17, 2.0],
                "line-dasharray": [2, 2]
              }
            },
            {
              "id": "road-minor-casing",
              "type": "line",
              "source": "${sourceConfig.id}",
              "source-layer": "transportation",
              "filter": ["match", ["get", "class"], ["minor", "service"], true, false],
              "layout": {
                "line-cap": "round",
                "line-join": "round"
              },
              "paint": {
                "line-color": "${p.minorCasing}",
                "line-width": ["interpolate", ["linear"], ["zoom"], 12, 1.2, 15, 4.8, 18, 9.0]
              }
            },
            {
              "id": "road-secondary-casing",
              "type": "line",
              "source": "${sourceConfig.id}",
              "source-layer": "transportation",
              "filter": ["match", ["get", "class"], ["secondary", "tertiary"], true, false],
              "layout": {
                "line-cap": "round",
                "line-join": "round"
              },
              "paint": {
                "line-color": "${p.secondaryCasing}",
                "line-width": ["interpolate", ["linear"], ["zoom"], 9, 1.4, 14, 6.2, 18, 12.5]
              }
            },
            {
              "id": "road-major-casing",
              "type": "line",
              "source": "${sourceConfig.id}",
              "source-layer": "transportation",
              "filter": ["match", ["get", "class"], ["primary", "trunk"], true, false],
              "layout": {
                "line-cap": "round",
                "line-join": "round"
              },
              "paint": {
                "line-color": "${p.majorCasing}",
                "line-width": ["interpolate", ["linear"], ["zoom"], 7, 1.5, 14, 7.6, 18, 14.5]
              }
            },
            {
              "id": "road-motorway-casing",
              "type": "line",
              "source": "${sourceConfig.id}",
              "source-layer": "transportation",
              "filter": ["==", ["get", "class"], "motorway"],
              "layout": {
                "line-cap": "round",
                "line-join": "round"
              },
              "paint": {
                "line-color": "${p.motorwayCasing}",
                "line-width": ["interpolate", ["linear"], ["zoom"], 6, 1.6, 14, 8.8, 18, 16.0]
              }
            },
            {
              "id": "road-minor-fill",
              "type": "line",
              "source": "${sourceConfig.id}",
              "source-layer": "transportation",
              "filter": ["match", ["get", "class"], ["minor", "service"], true, false],
              "layout": {
                "line-cap": "round",
                "line-join": "round"
              },
              "paint": {
                "line-color": "${p.minorFill}",
                "line-width": ["interpolate", ["linear"], ["zoom"], 12, 0.7, 15, 3.4, 18, 7.2]
              }
            },
            {
              "id": "road-secondary-fill",
              "type": "line",
              "source": "${sourceConfig.id}",
              "source-layer": "transportation",
              "filter": ["match", ["get", "class"], ["secondary", "tertiary"], true, false],
              "layout": {
                "line-cap": "round",
                "line-join": "round"
              },
              "paint": {
                "line-color": "${p.secondaryFill}",
                "line-width": ["interpolate", ["linear"], ["zoom"], 9, 0.8, 14, 4.6, 18, 10.2]
              }
            },
            {
              "id": "road-major-fill",
              "type": "line",
              "source": "${sourceConfig.id}",
              "source-layer": "transportation",
              "filter": ["match", ["get", "class"], ["primary", "trunk"], true, false],
              "layout": {
                "line-cap": "round",
                "line-join": "round"
              },
              "paint": {
                "line-color": "${p.majorFill}",
                "line-width": ["interpolate", ["linear"], ["zoom"], 7, 1.0, 14, 5.8, 18, 12.0]
              }
            },
            {
              "id": "road-motorway-fill",
              "type": "line",
              "source": "${sourceConfig.id}",
              "source-layer": "transportation",
              "filter": ["==", ["get", "class"], "motorway"],
              "layout": {
                "line-cap": "round",
                "line-join": "round"
              },
              "paint": {
                "line-color": "${p.motorwayFill}",
                "line-width": ["interpolate", ["linear"], ["zoom"], 6, 1.1, 14, 6.8, 18, 13.5]
              }
            },
            {
              "id": "boundary-line",
              "type": "line",
              "source": "${sourceConfig.id}",
              "source-layer": "boundary",
              "filter": ["<=", ["coalesce", ["get", "admin_level"], 99], 4],
              "paint": {
                "line-color": "${p.boundaryLine}",
                "line-width": 0.9,
                "line-dasharray": [4, 3]
              }
            }
          ]
        }
        """.trimIndent()
    }
}
