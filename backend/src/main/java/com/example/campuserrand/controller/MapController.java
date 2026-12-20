package com.example.campuserrand.controller;

import com.example.campuserrand.common.ApiResponse;
import com.example.campuserrand.common.BusinessException;
import com.example.campuserrand.vo.MapGeocodeVO;
import com.example.campuserrand.vo.MapPointVO;
import com.example.campuserrand.vo.MapRouteVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@RestController
@RequestMapping("/api/map")
public class MapController {
    private static final String DEFAULT_CITY_ADCODE = "360100";

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${amap.web-service-key:}")
    private String configuredAmapKey;

    public MapController(RestTemplateBuilder restTemplateBuilder, ObjectMapper objectMapper) {
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofSeconds(5))
                .setReadTimeout(Duration.ofSeconds(8))
                .build();
        this.objectMapper = objectMapper;
    }

    @GetMapping("/geocode")
    public ApiResponse<MapGeocodeVO> geocode(@RequestParam String address,
                                             @RequestParam(defaultValue = DEFAULT_CITY_ADCODE) String city) {
        String normalizedAddress = normalizeAddress(address);
        String url = UriComponentsBuilder.fromHttpUrl("https://restapi.amap.com/v3/geocode/geo")
                .queryParam("key", amapKey())
                .queryParam("address", normalizedAddress)
                .queryParam("city", normalizeCity(city))
                .queryParam("output", "JSON")
                .encode()
                .toUriString();

        JsonNode root = getAmapJson(url);
        if (!"1".equals(root.path("status").asText())) {
            return ApiResponse.ok(searchPoi(normalizedAddress, normalizeCity(city)));
        }

        JsonNode geocodes = root.path("geocodes");
        if (!geocodes.isArray() || geocodes.isEmpty()) {
            return ApiResponse.ok(searchPoi(normalizedAddress, normalizeCity(city)));
        }

        return ApiResponse.ok(toGeocodeVO(geocodes.get(0), normalizedAddress, "formatted_address", "AMAP"));
    }

    private MapGeocodeVO searchPoi(String keyword, String city) {
        String url = "https://restapi.amap.com/v3/place/text"
                + "?key=" + encode(amapKey())
                + "&keywords=" + encode(keyword)
                + "&city=" + encode(city)
                + "&citylimit=true"
                + "&offset=1"
                + "&page=1"
                + "&output=JSON";

        JsonNode root = getAmapJson(url);
        if (!"1".equals(root.path("status").asText())) {
            throw new BusinessException("Amap POI search failed: " + amapError(root));
        }

        JsonNode pois = root.path("pois");
        if (!pois.isArray() || pois.isEmpty()) {
            throw new BusinessException("No coordinate matched for this address");
        }

        return toGeocodeVO(pois.get(0), keyword, "name", "AMAP_POI");
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private MapGeocodeVO toGeocodeVO(JsonNode node, String fallbackAddress, String addressField, String provider) {
        String[] parts = node.path("location").asText("").split(",");
        if (parts.length != 2) {
            throw new BusinessException("Amap returned an invalid coordinate");
        }
        MapGeocodeVO vo = new MapGeocodeVO();
        vo.setProvider(provider);
        vo.setFormattedAddress(node.path(addressField).asText(fallbackAddress));
        vo.setLongitude(parseCoordinate(parts[0], "longitude"));
        vo.setLatitude(parseCoordinate(parts[1], "latitude"));
        return vo;
    }

    @GetMapping("/bicycling-route")
    public ApiResponse<MapRouteVO> bicyclingRoute(@RequestParam BigDecimal originLat,
                                                  @RequestParam BigDecimal originLng,
                                                  @RequestParam BigDecimal destinationLat,
                                                  @RequestParam BigDecimal destinationLng) {
        validatePoint(originLat, originLng, "origin");
        validatePoint(destinationLat, destinationLng, "destination");

        String url = UriComponentsBuilder.fromHttpUrl("https://restapi.amap.com/v4/direction/bicycling")
                .queryParam("key", amapKey())
                .queryParam("origin", originLng + "," + originLat)
                .queryParam("destination", destinationLng + "," + destinationLat)
                .queryParam("output", "JSON")
                .encode()
                .toUriString();

        JsonNode root = getAmapJson(url);
        if (root.has("errcode") && root.path("errcode").asInt(-1) != 0) {
            throw new BusinessException("Amap bicycling route failed: " + amapError(root));
        }

        JsonNode paths = root.path("data").path("paths");
        if (!paths.isArray() || paths.isEmpty()) {
            throw new BusinessException("Amap returned no bicycling route");
        }

        JsonNode path = paths.get(0);
        MapRouteVO vo = new MapRouteVO();
        vo.setProvider("AMAP");
        vo.setMode("BICYCLING");
        vo.setDistanceMeters(toInteger(path.path("distance")));
        vo.setDurationSeconds(toInteger(path.path("duration")));
        appendRoutePoints(vo, path.path("steps"));

        if (vo.getPoints().size() < 2) {
            throw new BusinessException("Amap returned too few route points");
        }
        return ApiResponse.ok(vo);
    }

    private JsonNode getAmapJson(String url) {
        try {
            ResponseEntity<String> response = restTemplate.getForEntity(URI.create(url), String.class);
            return objectMapper.readTree(response.getBody());
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("Amap service is temporarily unavailable: " + e.getMessage());
        }
    }

    private void appendRoutePoints(MapRouteVO vo, JsonNode steps) {
        if (!steps.isArray()) {
            return;
        }
        BigDecimal lastLat = null;
        BigDecimal lastLng = null;
        for (JsonNode step : steps) {
            String polyline = step.path("polyline").asText("");
            if (polyline.isBlank()) {
                continue;
            }
            for (String item : polyline.split(";")) {
                String[] parts = item.split(",");
                if (parts.length != 2) {
                    continue;
                }
                try {
                    BigDecimal lng = parseCoordinate(parts[0], "longitude");
                    BigDecimal lat = parseCoordinate(parts[1], "latitude");
                    if (lat.equals(lastLat) && lng.equals(lastLng)) {
                        continue;
                    }
                    vo.getPoints().add(new MapPointVO(lat, lng));
                    lastLat = lat;
                    lastLng = lng;
                } catch (BusinessException ignored) {
                }
            }
        }
    }

    private String amapKey() {
        String env = System.getenv("AMAP_WEB_SERVICE_KEY");
        if (configuredAmapKey != null && !configuredAmapKey.isBlank()) {
            return configuredAmapKey.trim();
        }
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        throw new BusinessException("Amap web service key is not configured. Set AMAP_WEB_SERVICE_KEY or amap.web-service-key.");
    }

    private String normalizeAddress(String address) {
        if (address == null || address.trim().length() < 2) {
            throw new BusinessException("Address cannot be empty");
        }
        return address.trim();
    }

    private String normalizeCity(String city) {
        if (city == null || city.trim().isEmpty()) {
            return DEFAULT_CITY_ADCODE;
        }
        String trimmed = city.trim();
        if (trimmed.matches("\\d{6}")) {
            return trimmed;
        }
        return DEFAULT_CITY_ADCODE;
    }

    private void validatePoint(BigDecimal lat, BigDecimal lng, String label) {
        if (lat == null || lng == null) {
            throw new BusinessException(label + " coordinate cannot be empty");
        }
        if (lat.compareTo(BigDecimal.valueOf(-90)) < 0 || lat.compareTo(BigDecimal.valueOf(90)) > 0
                || lng.compareTo(BigDecimal.valueOf(-180)) < 0 || lng.compareTo(BigDecimal.valueOf(180)) > 0) {
            throw new BusinessException(label + " coordinate is out of range");
        }
    }

    private BigDecimal parseCoordinate(String value, String label) {
        try {
            return new BigDecimal(value.trim());
        } catch (Exception e) {
            throw new BusinessException("Invalid " + label + " coordinate");
        }
    }

    private Integer toInteger(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }
        try {
            return (int) Math.round(Double.parseDouble(node.asText()));
        } catch (Exception e) {
            return null;
        }
    }

    private String amapError(JsonNode root) {
        String msg = root.path("errmsg").asText("");
        if (msg.isBlank()) {
            msg = root.path("info").asText("");
        }
        if (msg.isBlank()) {
            msg = "unknown error";
        }
        String code = root.path("errcode").asText(root.path("infocode").asText(""));
        return code.isBlank() ? msg : msg + " (" + code + ")";
    }
}
