package com.hmd.warehouseserver.warehouse.service;

import com.hmd.warehouseserver.warehouse.dto.*;
import com.hmd.warehouseserver.warehouse.entity.Block;
import com.hmd.warehouseserver.warehouse.entity.Layout;
import com.hmd.warehouseserver.warehouse.entity.XyCoordinate;
import com.hmd.warehouseserver.warehouse.repository.BlockRepository;
import com.hmd.warehouseserver.warehouse.repository.LayoutRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class WarehouseService {

    private final LayoutRepository layoutRepository;
    private final BlockRepository blockRepository;

    /** Matrix-row regex: a line counts as a matrix row only if it contains
     *  one-character tokens drawn from the cell alphabet (digits, x/X, y/Y, '.', whitespace). */
    private static final Pattern MATRIX_ROW_PATTERN = Pattern.compile("^[0-9xXyY.\\s]+$");

    /** Cell codes that block AGV traversal. Today the planner only treats {@code "6"}
     *  as a shelf; if the alphabet ever grows, extend this set. */
    private static final Set<String> SHELF_CELL_CODES = Set.of("6");


    public List<LayoutSummary> listLayouts() {
        return layoutRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toLayoutSummary)
                .toList();
    }

    public LayoutResponse getLayoutById(UUID id) {
        Layout layout = layoutRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Layout not found: " + id));
        return toLayoutResponse(layout, loadBlocks(layout.getId()));
    }

    public List<BlockResponse> getLayoutBlocks(UUID layoutId) {
        requireLayout(layoutId);
        return loadBlocks(layoutId).stream().map(this::toBlockResponse).toList();
    }


    @Transactional
    public LayoutResponse createLayout(CreateLayoutRequest request) {
        assertUniqueLayoutName(request.getName());
        validateLayoutInputs(
                request.getMatrix(),
                request.getVehicleStartPos(),
                request.getVehicleDropPos(),
                request.getVehicleAreaWidth(),
                request.getVehicleAreaHeight(),
                request.getVehicleCellMovingTime(),
                request.getVehiclePickingTime()
        );

        String layoutName = request.getName().trim();
        Layout layout = Layout.builder()
                .name(layoutName)
                .matrix(request.getMatrix())
                .vehicleStartPos(request.getVehicleStartPos())
                .vehicleDropPos(request.getVehicleDropPos())
                .vehicleAreaWidth(request.getVehicleAreaWidth())
                .vehicleAreaHeight(request.getVehicleAreaHeight())
                .vehicleCellMovingTime(request.getVehicleCellMovingTime())
                .vehiclePickingTime(request.getVehiclePickingTime())
                .build();

        Layout saved = layoutRepository.save(layout);

        List<Block> savedBlocks = List.of();
        if (request.getBlocks() != null && !request.getBlocks().isEmpty()) {
            savedBlocks = persistBlocksFor(saved, request.getBlocks());
        }

        return toLayoutResponse(saved, savedBlocks);
    }

    @Transactional
    public UploadLayoutResponse uploadLayoutFromText(String name, String fileContent) {
        assertUniqueLayoutName(name);
        ParsedLayout parsed = parseLayoutFile(fileContent);

        validateLayoutInputs(
                parsed.matrix(),
                parsed.startPos(),
                parsed.dropPos(),
                parsed.vehicleAreaWidth(),
                parsed.vehicleAreaHeight(),
                parsed.vehicleCellMovingTime(),
                parsed.vehiclePickingTime()
        );

        String layoutName = name.trim();
        Layout layout = Layout.builder()
                .name(layoutName)
                .matrix(parsed.matrix())
                .vehicleStartPos(parsed.startPos())
                .vehicleDropPos(parsed.dropPos())
                .vehicleAreaWidth(parsed.vehicleAreaWidth())
                .vehicleAreaHeight(parsed.vehicleAreaHeight())
                .vehicleCellMovingTime(parsed.vehicleCellMovingTime())
                .vehiclePickingTime(parsed.vehiclePickingTime())
                .build();

        Layout saved = layoutRepository.save(layout);

        return UploadLayoutResponse.builder()
                .id(saved.getId())
                .name(saved.getName())
                .message("Layout uploaded successfully")
                .matrix(saved.getMatrix())
                .startPos(saved.getVehicleStartPos())
                .dropPos(saved.getVehicleDropPos())
                .vehicleAreaWidth(saved.getVehicleAreaWidth())
                .vehicleAreaHeight(saved.getVehicleAreaHeight())
                .vehicleCellMovingTime(saved.getVehicleCellMovingTime())
                .vehiclePickingTime(saved.getVehiclePickingTime())
                .build();
    }

    @Transactional
    public void deleteLayout(UUID id) {
        Layout layout = layoutRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Layout not found: " + id));

        // blocks are removed via cascade=ALL + orphanRemoval=true on Layout.blocks
        layoutRepository.delete(layout);
    }

    @Transactional
    public List<BlockResponse> setupBlocks(UUID layoutId, SetupBlocksRequest request) {
        Layout layout = requireLayout(layoutId);
        blockRepository.deleteAllByLayoutId(layout.getId());
        blockRepository.flush();
        List<Block> saved = persistBlocksFor(layout, request.getBlocks());
        return saved.stream().map(this::toBlockResponse).toList();
    }


    /**
     * Reject layout inputs that would let a downstream component crash or behave
     * incorrectly. Each rule throws {@link IllegalArgumentException} with a
     * specific message so the {@code GlobalExceptionHandler} can surface it as
     * a 400 response.
     */
    private void validateLayoutInputs(
            List<List<String>> matrix,
            XyCoordinate startPos,
            XyCoordinate dropPos,
            int vehicleAreaWidth,
            int vehicleAreaHeight,
            double vehicleCellMovingTime,
            double vehiclePickingTime
    ) {
        if (matrix == null || matrix.isEmpty()) {
            throw new IllegalArgumentException("matrix must contain at least one row");
        }

        int height = matrix.size();
        int width = matrix.get(0).size();
        if (width == 0) {
            throw new IllegalArgumentException("matrix rows must contain at least one cell");
        }

        // Row uniformity + non-null cell contents.
        for (int y = 0; y < height; y++) {
            List<String> row = matrix.get(y);
            if (row == null) {
                throw new IllegalArgumentException("matrix row " + y + " is null");
            }
            if (row.size() != width) {
                throw new IllegalArgumentException(
                        "matrix rows have inconsistent width: row 0 has " + width
                                + " cells, row " + y + " has " + row.size());
            }
            for (int x = 0; x < width; x++) {
                String cell = row.get(x);
                if (cell == null || cell.isEmpty()) {
                    throw new IllegalArgumentException(
                            "matrix cell (" + x + ", " + y + ") is null or empty");
                }
            }
        }

        if (startPos == null) {
            throw new IllegalArgumentException("vehicleStartPos is required");
        }
        if (dropPos == null) {
            throw new IllegalArgumentException("vehicleDropPos is required");
        }

        assertCellInBounds("vehicleStartPos", startPos, width, height);
        assertCellInBounds("vehicleDropPos", dropPos, width, height);

        String startCell = matrix.get(startPos.getY()).get(startPos.getX());
        if (SHELF_CELL_CODES.contains(startCell)) {
            throw new IllegalArgumentException(
                    "vehicleStartPos (" + startPos.getX() + ", " + startPos.getY()
                            + ") lands on a shelf cell '" + startCell + "'");
        }

        String dropCell = matrix.get(dropPos.getY()).get(dropPos.getX());
        if (SHELF_CELL_CODES.contains(dropCell)) {
            throw new IllegalArgumentException(
                    "vehicleDropPos (" + dropPos.getX() + ", " + dropPos.getY()
                            + ") lands on a shelf cell '" + dropCell + "'");
        }

        if (vehicleAreaWidth < 0) {
            throw new IllegalArgumentException("vehicleAreaWidth must be >= 0");
        }
        if (vehicleAreaHeight < 0) {
            throw new IllegalArgumentException("vehicleAreaHeight must be >= 0");
        }
        if (vehicleAreaWidth > 0 && startPos.getX() + vehicleAreaWidth > width) {
            throw new IllegalArgumentException(
                    "vehicleAreaWidth (" + vehicleAreaWidth + ") overflows the matrix from x="
                            + startPos.getX() + " (matrix width " + width + ")");
        }
        if (vehicleAreaHeight > 0 && startPos.getY() + vehicleAreaHeight > height) {
            throw new IllegalArgumentException(
                    "vehicleAreaHeight (" + vehicleAreaHeight + ") overflows the matrix from y="
                            + startPos.getY() + " (matrix height " + height + ")");
        }

        if (vehicleCellMovingTime < 0) {
            throw new IllegalArgumentException("vehicleCellMovingTime must be >= 0");
        }
        if (vehiclePickingTime < 0) {
            throw new IllegalArgumentException("vehiclePickingTime must be >= 0");
        }
    }

    private void assertCellInBounds(String label, XyCoordinate pos, int width, int height) {
        if (pos.getX() < 0 || pos.getX() >= width || pos.getY() < 0 || pos.getY() >= height) {
            throw new IllegalArgumentException(
                    label + " (" + pos.getX() + ", " + pos.getY() + ") is outside the matrix bounds "
                            + width + "x" + height);
        }
    }


    private Layout requireLayout(UUID layoutId) {
        return layoutRepository.findById(layoutId)
                .orElseThrow(() -> new IllegalArgumentException("Layout not found: " + layoutId));
    }

    private void assertUniqueLayoutName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Layout name is required");
        }
        if (layoutRepository.existsByNameIgnoreCase(name.trim())) {
            throw new IllegalArgumentException("Layout name already exists: " + name.trim());
        }
    }

    private List<Block> loadBlocks(UUID layoutId) {
        return blockRepository.findByLayoutIdOrderByBlockOrder(layoutId);
    }

    private List<Block> persistBlocksFor(Layout layout, List<BlockDto> blockDtos) {
        List<Block> blocks = blockDtos.stream()
                .map(dto -> Block.builder()
                        .layout(layout)
                        .rootXCoordinate(dto.getRootXCoordinate())
                        .rootYCoordinate(dto.getRootYCoordinate())
                        .direction(dto.getDirection())
                        .numberOfShelf(dto.getNumberOfShelf())
                        .blockOrder(dto.getBlockOrder())
                        .build())
                .toList();
        return blockRepository.saveAll(blocks);
    }

    /**
     * Parses the text upload format. Recognised keys (case-sensitive):
     * <pre>
     *   startPos: x-y
     *   dropPos: x-y
     *   vehicleAreaWidth: N
     *   vehicleAreaHeight: M
     *   cellMovingTime: 0.5           # seconds per traversed cell (optional, default 0)
     *   pickingTime: 2.0              # seconds per pick action  (optional, default 0)
     * </pre>
     * Matrix rows are any subsequent lines whose tokens match the cell alphabet.
     */
    private ParsedLayout parseLayoutFile(String fileContent) {
        String[] lines = fileContent.trim().split("\n");

        XyCoordinate startPos = null;
        XyCoordinate dropPos = null;
        int vehicleAreaWidth = 0;
        int vehicleAreaHeight = 0;
        double cellMovingTime = 0;
        double pickingTime = 0;
        List<List<String>> matrix = new ArrayList<>();

        for (String line : lines) {
            String trimmed = line.trim();

            if (trimmed.startsWith("startPos:")) {
                startPos = parseXyCoordinate("startPos", trimmed.substring("startPos:".length()));
            } else if (trimmed.startsWith("dropPos:")) {
                dropPos = parseXyCoordinate("dropPos", trimmed.substring("dropPos:".length()));
            } else if (trimmed.startsWith("vehicleAreaWidth:")) {
                vehicleAreaWidth = parseIntField("vehicleAreaWidth",
                        trimmed.substring("vehicleAreaWidth:".length()));
            } else if (trimmed.startsWith("vehicleAreaHeight:")) {
                vehicleAreaHeight = parseIntField("vehicleAreaHeight",
                        trimmed.substring("vehicleAreaHeight:".length()));
            } else if (trimmed.startsWith("cellMovingTime:")
                    || trimmed.startsWith("vehicleCellMovingTime:")) {
                String raw = trimmed.startsWith("cellMovingTime:")
                        ? trimmed.substring("cellMovingTime:".length())
                        : trimmed.substring("vehicleCellMovingTime:".length());
                cellMovingTime = parseDoubleField("cellMovingTime", raw);
            } else if (trimmed.startsWith("pickingTime:")
                    || trimmed.startsWith("vehiclePickingTime:")) {
                String raw = trimmed.startsWith("pickingTime:")
                        ? trimmed.substring("pickingTime:".length())
                        : trimmed.substring("vehiclePickingTime:".length());
                pickingTime = parseDoubleField("pickingTime", raw);
            } else if (!trimmed.isEmpty() && MATRIX_ROW_PATTERN.matcher(trimmed).matches()) {
                List<String> row = List.of(trimmed.split("\\s+"));
                matrix.add(row);
            }
        }

        if (startPos == null || dropPos == null) {
            throw new IllegalArgumentException("Missing startPos or dropPos in the uploaded layout");
        }
        if (matrix.isEmpty()) {
            throw new IllegalArgumentException("Uploaded layout contains no matrix rows");
        }

        return new ParsedLayout(matrix, startPos, dropPos, vehicleAreaWidth, vehicleAreaHeight,
                cellMovingTime, pickingTime);
    }

    private XyCoordinate parseXyCoordinate(String fieldName, String raw) {
        String[] parts = raw.trim().split("-");
        if (parts.length != 2) {
            throw new IllegalArgumentException(
                    fieldName + " must look like 'x-y', got: '" + raw.trim() + "'");
        }
        try {
            return new XyCoordinate(Integer.parseInt(parts[0].trim()),
                    Integer.parseInt(parts[1].trim()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    fieldName + " has a non-integer coordinate: '" + raw.trim() + "'");
        }
    }

    private int parseIntField(String fieldName, String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    fieldName + " must be an integer, got: '" + raw.trim() + "'");
        }
    }

    private double parseDoubleField(String fieldName, String raw) {
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    fieldName + " must be a number, got: '" + raw.trim() + "'");
        }
    }

    private LayoutResponse toLayoutResponse(Layout layout, List<Block> blocks) {
        return LayoutResponse.builder()
                .id(layout.getId())
                .name(layout.getName())
                .matrix(layout.getMatrix())
                .vehicleStartPos(layout.getVehicleStartPos())
                .vehicleDropPos(layout.getVehicleDropPos())
                .vehicleAreaWidth(layout.getVehicleAreaWidth())
                .vehicleAreaHeight(layout.getVehicleAreaHeight())
                .vehicleCellMovingTime(layout.getVehicleCellMovingTime())
                .vehiclePickingTime(layout.getVehiclePickingTime())
                .createdAt(layout.getCreatedAt())
                .updatedAt(layout.getUpdatedAt())
                .createdBy(layout.getCreatedBy())
                .updatedBy(layout.getUpdatedBy())
                .blocks(blocks == null ? List.of()
                        : blocks.stream().map(this::toBlockResponse).toList())
                .build();
    }

    private LayoutSummary toLayoutSummary(Layout layout) {
        return LayoutSummary.builder()
                .id(layout.getId())
                .name(layout.getName())
                .vehicleAreaWidth(layout.getVehicleAreaWidth())
                .vehicleAreaHeight(layout.getVehicleAreaHeight())
                .createdAt(layout.getCreatedAt())
                .updatedAt(layout.getUpdatedAt())
                .createdBy(layout.getCreatedBy())
                .updatedBy(layout.getUpdatedBy())
                .build();
    }

    private BlockResponse toBlockResponse(Block block) {
        return BlockResponse.builder()
                .id(block.getId())
                .rootXCoordinate(block.getRootXCoordinate())
                .rootYCoordinate(block.getRootYCoordinate())
                .direction(block.getDirection())
                .numberOfShelf(block.getNumberOfShelf())
                .blockOrder(block.getBlockOrder())
                .build();
    }

    private record ParsedLayout(
            List<List<String>> matrix,
            XyCoordinate startPos,
            XyCoordinate dropPos,
            int vehicleAreaWidth,
            int vehicleAreaHeight,
            double vehicleCellMovingTime,
            double vehiclePickingTime
    ) {}
}
