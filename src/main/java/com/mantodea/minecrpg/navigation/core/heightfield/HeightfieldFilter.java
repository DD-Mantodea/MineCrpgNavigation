package com.mantodea.minecrpg.navigation.core.heightfield;

public final class HeightfieldFilter {
    private HeightfieldFilter() {}

    public static void filter(Heightfield heightfield, int walkableHeight, int walkableClimb) {
        validate(heightfield, walkableHeight, walkableClimb);

        filterLowHangingWalkableObstacles(heightfield, walkableClimb);

        filterLedgeSpans(heightfield, walkableHeight, walkableClimb);

        filterWalkableLowHeightSpans(heightfield, walkableHeight);
    }

    public static void filterLowHangingWalkableObstacles(Heightfield heightfield, int walkableClimb) {
        validate(heightfield, 1, walkableClimb);

        for (var z = 0; z < heightfield.getDepth(); z++) {
            for (var x = 0; x < heightfield.getWidth(); x++) {
                var spans = heightfield.getCell(x, z).getSpans();

                Span previous = null;

                var previousWalkable = false;

                var previousArea = NavigationArea.NULL;

                for (var span : spans) {
                    var walkable = span.getArea().isWalkable();

                    if (!walkable && previousWalkable) {
                        var heightDiff = Math.abs(span.getSMax() - previous.getSMax());

                        if (heightDiff <= walkableClimb) 
                            span.setArea(previousArea);
                    }

                    previous = span;
                    previousWalkable = walkable;
                    previousArea = span.getArea();
                }
            }
        }
    }

    public static void filterLedgeSpans(Heightfield heightfield, int walkableHeight, int walkableClimb) {
        validate(heightfield, walkableHeight, walkableClimb);

        var maxHeight = (int) Math.ceil((heightfield.getMaxY() - heightfield.getMinY()) / heightfield.getCellHeight());

        for (var z = 0; z < heightfield.getDepth(); z++) {
            for (var x = 0; x < heightfield.getWidth(); x++) {
                var spans = heightfield.getCell(x, z).getSpans();

                for (var i = 0; i < spans.size(); i++) {
                    var span = spans.get(i);

                    if (!span.getArea().isWalkable())
                        continue;

                    var bot = span.getSMax();

                    var top = i + 1 < spans.size()
                        ? spans.get(i + 1).getSMin()
                        : maxHeight;

                    var minNeighborHeight = Long.MAX_VALUE;

                    var accessibleNeighborMinHeight = bot;
                    var accessibleNeighborMaxHeight = top;

                    var ledge = false;

                    for (var dir = 0; dir < 4; dir++) {
                        var nx = x;
                        var nz = z;

                        switch (dir) {
                            case 0 -> nx++;
                            case 1 -> nz++;
                            case 2 -> nx--;
                            case 3 -> nz--;
                            default -> throw new IllegalStateException("Unexpected value: " + dir);
                        }

                        if (nx < 0 || nz < 0 || nx >= heightfield.getWidth() || nz >= heightfield.getDepth()) {
                            ledge = true;

                            break;
                        }

                        var neighbors = heightfield.getCell(nx, nz).getSpans();

                        var neighborTop = neighbors.isEmpty()
                            ? maxHeight
                            : neighbors.get(0).getSMin();

                        if (Math.min(top, neighborTop) - bot >= walkableHeight) {
                            ledge = true;

                            break;
                        }

                        for (var j = 0; j < neighbors.size(); j++) {
                            var neighbor = neighbors.get(j);

                            var neighborBot = neighbor.getSMax();

                            neighborTop = j + 1 < neighbors.size()
                                ? neighbors.get(j + 1).getSMin()
                                : maxHeight;

                            var overlap = Math.min(top, neighborTop) - Math.max(bot, neighborBot);

                            if (overlap < walkableHeight) 
                                continue;

                            var heightDiff = neighborBot - bot;

                            minNeighborHeight = Math.min(minNeighborHeight, heightDiff);

                            if (Math.abs(heightDiff) <= walkableClimb) {
                                accessibleNeighborMinHeight = Math.min(accessibleNeighborMinHeight, neighborBot);

                                accessibleNeighborMaxHeight = Math.max(accessibleNeighborMaxHeight, neighborBot);
                            }
                            else if (heightDiff < -walkableClimb)
                                break;
                        }
                    }

                    if (ledge || minNeighborHeight < -walkableClimb || accessibleNeighborMaxHeight - accessibleNeighborMinHeight > walkableClimb)
                        span.setArea(NavigationArea.NULL);
                }
            }
        }
    }

    public static void filterWalkableLowHeightSpans(Heightfield heightfield, int walkableHeight) {
        validate(heightfield, walkableHeight, 0);

        var maxHeight = (int) Math.ceil((heightfield.getMaxY() - heightfield.getMinY()) / heightfield.getCellHeight());

        for (var z = 0; z < heightfield.getDepth(); z++) {
            for (var x = 0; x < heightfield.getWidth(); x++) {
                var spans = heightfield.getCell(x, z).getSpans();

                for (var i = 0; i < spans.size(); i++) {
                    var span = spans.get(i);

                    if (!span.getArea().isWalkable())
                        continue;

                    var bot = span.getSMax();

                    var top = i + 1 < spans.size()
                        ? spans.get(i + 1).getSMin()
                        : maxHeight;

                    if (top - bot < walkableHeight)
                        span.setArea(NavigationArea.NULL);
                }
            }
        }
    }

    private static void validate(Heightfield heightfield, int walkableHeight, int walkableClimb) {
        if (heightfield == null)
            throw new IllegalArgumentException("Heightfield cannot be null");

        if (walkableHeight <= 0)
            throw new IllegalArgumentException("Walkable height must be positive");

        if (walkableClimb < 0)
            throw new IllegalArgumentException("Walkable climb cannot be negative");
    }
}
