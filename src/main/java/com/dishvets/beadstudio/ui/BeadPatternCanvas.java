package com.dishvets.beadstudio.ui;

import com.dishvets.beadstudio.model.BeadArticle;
import com.dishvets.beadstudio.model.BeadProject;
import com.dishvets.beadstudio.model.LegendEntry;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Interactive JavaFX Canvas for rendering and editing the bead embroidery pattern grid.
 */
public final class BeadPatternCanvas extends Canvas {

    public record CellChange(int row, int col, int oldLegendId, int newLegendId) {
    }

    public record CellHoverInfo(int row, int col, LegendEntry entry) {
    }

    private static final double BASE_CELL_SIZE = 22.0;
    private static final double RULER_OFFSET = 26.0;

    private BeadProject project;
    private double zoomScale = 1.0;
    private boolean showGrid = true;
    private boolean showSymbols = true;
    private boolean interactive = true;
    private boolean showRulers = true;
    private int activeLegendId = 0;

    private Consumer<CellHoverInfo> onCellHover;
    private Consumer<List<CellChange>> onStrokeCommitted;
    private Runnable onLiveCellPainted;

    private final List<CellChange> activeStroke = new ArrayList<>();
    private boolean painting = false;

    /**
     * Creates an interactive bead pattern canvas with mouse painting and hover handlers attached.
     */
    public BeadPatternCanvas() {
        addEventHandler(MouseEvent.MOUSE_PRESSED, this::handleMousePressed);
        addEventHandler(MouseEvent.MOUSE_DRAGGED, this::handleMouseDragged);
        addEventHandler(MouseEvent.MOUSE_RELEASED, this::handleMouseReleased);
        addEventHandler(MouseEvent.MOUSE_MOVED, this::handleMouseMoved);
    }

    /**
     * Enables or disables interactive mouse painting on this canvas.
     *
     * @param interactive {@code true} to allow click/drag bead painting
     */
    public void setInteractive(boolean interactive) {
        this.interactive = interactive;
    }

    /**
     * Enables or disables coordinate ruler labels along the top and left edges.
     *
     * @param showRulers {@code true} to render row/column coordinate rulers
     */
    public void setShowRulers(boolean showRulers) {
        this.showRulers = showRulers;
    }

    /**
     * Binds a pattern project to this canvas and triggers a full redraw.
     *
     * @param project project to display (may be {@code null})
     */
    public void setProject(BeadProject project) {
        this.project = project;
        redraw();
    }

    /**
     * Updates the zoom multiplier and redraws the canvas.
     *
     * @param zoomScale scale factor (e.g., {@code 1.0} for 100%)
     */
    public void setZoomScale(double zoomScale) {
        this.zoomScale = zoomScale;
        redraw();
    }

    /**
     * Shows or hides 1x1 and 10x10 grid lines and redraws the canvas.
     *
     * @param showGrid {@code true} to draw grid lines
     */
    public void setShowGrid(boolean showGrid) {
        this.showGrid = showGrid;
        redraw();
    }

    /**
     * Shows or hides legend symbols inside bead cells and redraws the canvas.
     *
     * @param showSymbols {@code true} to draw symbols
     */
    public void setShowSymbols(boolean showSymbols) {
        this.showSymbols = showSymbols;
        redraw();
    }

    /**
     * Sets the active legend ID painted by primary mouse clicks and drags.
     *
     * @param activeLegendId legend entry ID to paint
     */
    public void setActiveLegendId(int activeLegendId) {
        this.activeLegendId = activeLegendId;
    }

    /**
     * Registers a listener notified when the pointer moves over a bead cell.
     *
     * @param onCellHover callback receiving hovered cell coordinates and legend entry
     */
    public void setOnCellHover(Consumer<CellHoverInfo> onCellHover) {
        this.onCellHover = onCellHover;
    }

    /**
     * Registers a listener invoked when a completed brush stroke modifies cells.
     *
     * @param onStrokeCommitted callback receiving the list of cell changes for undo/redo tracking
     */
    public void setOnStrokeCommitted(Consumer<List<CellChange>> onStrokeCommitted) {
        this.onStrokeCommitted = onStrokeCommitted;
    }

    /**
     * Registers a lightweight callback invoked immediately whenever a cell changes during painting.
     *
     * @param onLiveCellPainted callback invoked to refresh live BOM counts
     */
    public void setOnLiveCellPainted(Runnable onLiveCellPainted) {
        this.onLiveCellPainted = onLiveCellPainted;
    }

    /**
     * Repaints the full canvas including rulers, bead cells, symbols, and 10x10 grid lines.
     */
    public void redraw() {
        if (project == null || project.getGridWidth() == 0 || project.getGridHeight() == 0) {
            setWidth(400);
            setHeight(300);
            GraphicsContext gc = getGraphicsContext2D();
            gc.setFill(Color.WHITE);
            gc.fillRect(0, 0, getWidth(), getHeight());
            return;
        }

        int gridW = project.getGridWidth();
        int gridH = project.getGridHeight();
        double cellSize = BASE_CELL_SIZE * zoomScale;
        double ruler = showRulers ? RULER_OFFSET : 0.0;
        double padding = showRulers ? 8.0 : 2.0;

        double canvasW = Math.ceil(ruler + gridW * cellSize + padding);
        double canvasH = Math.ceil(ruler + gridH * cellSize + padding);
        setWidth(canvasW);
        setHeight(canvasH);

        GraphicsContext gc = getGraphicsContext2D();
        gc.setFill(Color.WHITE);
        gc.fillRect(0, 0, canvasW, canvasH);

        // Rulers
        if (showRulers) {
            gc.setFill(Color.web("#64748B"));
            gc.setFont(Font.font("System", 10));
            gc.setTextAlign(TextAlignment.CENTER);
            gc.setTextBaseline(VPos.CENTER);

            for (int c = 0; c < gridW; c++) {
                if ((c + 1) % 5 == 0 || c == 0) {
                    double x = ruler + c * cellSize + cellSize / 2.0;
                    gc.fillText(String.valueOf(c + 1), x, ruler / 2.0);
                }
            }
            for (int r = 0; r < gridH; r++) {
                if ((r + 1) % 5 == 0 || r == 0) {
                    double y = ruler + r * cellSize + cellSize / 2.0;
                    gc.fillText(String.valueOf(r + 1), ruler / 2.0, y);
                }
            }
        }

        Map<Integer, LegendEntry> legendMap = project.legendMap();
        int[][] matrix = project.getGridMatrix();
        Font symbolFont = Font.font("System", FontWeight.BOLD, Math.max(9, Math.floor(cellSize * 0.56)));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setTextBaseline(VPos.CENTER);

        // Draw cells
        for (int r = 0; r < gridH; r++) {
            for (int c = 0; c < gridW; c++) {
                LegendEntry entry = legendMap.get(matrix[r][c]);
                if (entry == null) {
                    continue;
                }
                BeadArticle art = entry.getArticle();
                double x = ruler + c * cellSize;
                double y = ruler + r * cellSize;

                gc.setFill(Color.web(art.hexColor()));
                gc.fillRect(x, y, cellSize, cellSize);

                if (cellSize >= 14.0) {
                    gc.setStroke(Color.rgb(0, 0, 0, 0.09));
                    gc.setLineWidth(1.0);
                    gc.strokeRect(x + 1.5, y + 1.5, cellSize - 3.0, cellSize - 3.0);
                }

                if (showSymbols && cellSize >= 11.0) {
                    gc.setFill(art.textDark() ? Color.web("#0F172A") : Color.WHITE);
                    gc.setFont(symbolFont);
                    gc.fillText(entry.getSymbol(), x + cellSize / 2.0, y + cellSize / 2.0);
                }
            }
        }

        // Draw 1x1 and 10x10 grid lines
        if (showGrid) {
            for (int c = 0; c <= gridW; c++) {
                double x = Math.round(ruler + c * cellSize) + 0.5;
                boolean major = (c % 10 == 0);
                gc.setStroke(major ? Color.web("#1E293B") : Color.web("#CBD5E1"));
                gc.setLineWidth(major ? 1.5 : 0.75);
                gc.strokeLine(x, ruler, x, ruler + gridH * cellSize);
            }
            for (int r = 0; r <= gridH; r++) {
                double y = Math.round(ruler + r * cellSize) + 0.5;
                boolean major = (r % 10 == 0);
                gc.setStroke(major ? Color.web("#1E293B") : Color.web("#CBD5E1"));
                gc.setLineWidth(major ? 1.5 : 0.75);
                gc.strokeLine(ruler, y, ruler + gridW * cellSize, y);
            }
        }
    }

    private void handleMousePressed(MouseEvent e) {
        if (!interactive || e.getButton() != MouseButton.PRIMARY || project == null) {
            return;
        }
        painting = true;
        activeStroke.clear();
        paintAt(e.getX(), e.getY());
        notifyHover(e.getX(), e.getY());
    }

    private void handleMouseDragged(MouseEvent e) {
        if (!interactive || project == null) {
            return;
        }
        notifyHover(e.getX(), e.getY());
        if (painting) {
            paintAt(e.getX(), e.getY());
        }
    }

    private void handleMouseReleased(MouseEvent e) {
        if (!interactive || !painting) {
            return;
        }
        painting = false;
        if (!activeStroke.isEmpty() && onStrokeCommitted != null) {
            onStrokeCommitted.accept(new ArrayList<>(activeStroke));
        }
        activeStroke.clear();
    }

    private void handleMouseMoved(MouseEvent e) {
        if (project != null) {
            notifyHover(e.getX(), e.getY());
        }
    }

    private void paintAt(double x, double y) {
        int[] rc = toCellCoords(x, y);
        if (rc == null) {
            return;
        }
        int row = rc[0];
        int col = rc[1];
        int[][] matrix = project.getGridMatrix();
        int oldId = matrix[row][col];
        if (oldId != activeLegendId) {
            matrix[row][col] = activeLegendId;
            activeStroke.add(new CellChange(row, col, oldId, activeLegendId));
            redraw();
            if (onLiveCellPainted != null) {
                onLiveCellPainted.run();
            }
        }
    }

    private void notifyHover(double x, double y) {
        if (onCellHover == null) {
            return;
        }
        int[] rc = toCellCoords(x, y);
        if (rc == null) {
            return;
        }
        int row = rc[0];
        int col = rc[1];
        int legendId = project.getGridMatrix()[row][col];
        LegendEntry entry = project.legendMap().get(legendId);
        onCellHover.accept(new CellHoverInfo(row, col, entry));
    }

    private int[] toCellCoords(double x, double y) {
        if (project == null) {
            return null;
        }
        double cellSize = BASE_CELL_SIZE * zoomScale;
        double ruler = showRulers ? RULER_OFFSET : 0.0;
        int col = (int) Math.floor((x - ruler) / cellSize);
        int row = (int) Math.floor((y - ruler) / cellSize);
        if (row >= 0 && row < project.getGridHeight() && col >= 0 && col < project.getGridWidth()) {
            return new int[]{row, col};
        }
        return null;
    }
}
