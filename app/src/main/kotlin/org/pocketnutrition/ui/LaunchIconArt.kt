// SPDX-License-Identifier: MPL-2.0
// The app icon's drawing in pieces, generated from the logo masters in pocket-nutrition-design
// (foundations/logo, masters.py --android-art), for the loading indicator and the still icon.
// Regenerate rather than edit.
package org.pocketnutrition.ui

import androidx.compose.ui.geometry.Offset

internal object LaunchIconArt {
    enum class Group { LEFT, RIGHT, LINE_LEFT, LINE_RIGHT, CARROT }

    /** Path data for PathParser, in the canvas; filled, then stroked with round caps and joins. ARGB colours. */
    class Piece(val group: Group, val fill: Long?, val stroke: Long?, val width: Float, val path: String)

    /** The drawing's canvas; the tile is a rounded square of it. */
    const val CANVAS = 1024f
    const val TILE_CORNER = 229f
    const val GROUND = 0xFF1F3D29

    /** Where each page turns: the binding's edges. */
    val gutterLeft = Offset(499.57f, 554.24f)
    val gutterRight = Offset(524.43f, 554.24f)

    /** The carrot turns about its centre. */
    val carrotPivot = Offset(572.26f, 473.85f)

    /**
     * In drawing order. Line pieces run from the binding outwards on the left page and from the
     * binding on the right page, so the left ones are revealed from their end.
     */
    val pieces = listOf(
        Piece(
            Group.LEFT, fill = 0xFF3E7A4E, stroke = 0xFF3E7A4E, width = 36.16f,
            path = "M499.57,384.74 Q499.57,339.54 456.74,318.41 C368.72,281.35 242.04,260.78 87.69,258.41 Q71.98,258.18 71.98,274 L71.98,755.38 Q71.98,771.20 87.69,771.54 C242.61,775.83 369.73,796.85 457.76,836.97 Q499.57,859.34 499.57,814.14 Z",
        ),
        Piece(
            Group.RIGHT, fill = 0xFF3E7A4E, stroke = 0xFF3E7A4E, width = 36.16f,
            path = "M524.43,384.74 Q524.43,339.54 567.26,318.41 C655.28,281.35 781.96,260.78 936.31,258.41 Q952.02,258.18 952.02,274 L952.02,755.38 Q952.02,771.20 936.31,771.54 C781.39,775.83 654.27,796.85 566.24,836.97 Q524.43,859.34 524.43,814.14 Z",
        ),
        Piece(
            Group.LEFT, fill = 0xFFD8CDB6, stroke = null, width = 0.00f,
            path = "M499.57,366.66 Q499.57,321.46 456.74,300.33 C368.72,263.27 242.04,242.70 87.69,240.33 Q71.98,240.10 71.98,255.92 L71.98,737.30 Q71.98,753.12 87.69,753.46 C242.61,757.75 369.73,778.77 457.76,818.89 Q499.57,841.26 499.57,796.06 Z",
        ),
        Piece(
            Group.RIGHT, fill = 0xFFD8CDB6, stroke = null, width = 0.00f,
            path = "M524.43,366.66 Q524.43,321.46 567.26,300.33 C655.28,263.27 781.96,242.70 936.31,240.33 Q952.02,240.10 952.02,255.92 L952.02,737.30 Q952.02,753.12 936.31,753.46 C781.39,757.75 654.27,778.77 566.24,818.89 Q524.43,841.26 524.43,796.06 Z",
        ),
        Piece(
            Group.LEFT, fill = 0xFFFAF7F0, stroke = null, width = 0.00f,
            path = "M499.57,339.54 Q499.57,294.34 456.74,273.21 C368.72,236.15 242.04,215.58 87.69,213.21 Q71.98,212.98 71.98,228.80 L71.98,710.18 Q71.98,726 87.69,726.34 C242.61,730.63 369.73,751.65 457.76,791.77 Q499.57,814.14 499.57,768.94 Z",
        ),
        Piece(
            Group.RIGHT, fill = 0xFFFAF7F0, stroke = null, width = 0.00f,
            path = "M524.43,339.54 Q524.43,294.34 567.26,273.21 C655.28,236.15 781.96,215.58 936.31,213.21 Q952.02,212.98 952.02,228.80 L952.02,710.18 Q952.02,726 936.31,726.34 C781.39,730.63 654.27,751.65 566.24,791.77 Q524.43,814.14 524.43,768.94 Z",
        ),
        Piece(
            Group.LINE_LEFT, fill = null, stroke = 0xFF4F8F5C, width = 45.20f,
            path = "M397.87,409.49 C328.60,388.69 242.95,375.59 144.30,370.28",
        ),
        Piece(
            Group.LINE_LEFT, fill = null, stroke = 0xFF4F8F5C, width = 45.20f,
            path = "M397.87,523.16 C328.60,502.03 242.95,488.81 144.30,483.28",
        ),
        Piece(
            Group.LINE_LEFT, fill = null, stroke = 0xFF4F8F5C, width = 45.20f,
            path = "M306.57,615.60 C257.52,606.45 203.28,600 144.30,596.39",
        ),
        Piece(
            Group.LINE_RIGHT, fill = null, stroke = 0xFF4F8F5C, width = 45.20f,
            path = "M750.09,496.84 C790.21,490.62 833.60,486.10 879.70,483.28",
        ),
        Piece(
            Group.LINE_RIGHT, fill = null, stroke = 0xFF4F8F5C, width = 45.20f,
            path = "M750.09,610.17 C777.21,605.99 805.80,602.49 835.63,599.89",
        ),
        Piece(
            Group.CARROT, fill = 0xFFE4D9C3, stroke = null, width = 0.00f,
            path = "M614.22,323.09 C616.57,316.25 622.80,312.10 631.47,309.94 C640.25,307.82 651.47,307.68 663.73,309.08 C676.03,310.36 689.45,313.32 702.45,317.57 C715.48,321.71 728.02,327 738.81,333.26 C749.49,339.48 758.33,346.65 763.87,354.05 C769.35,361.67 771.54,369.52 768.80,377.18 C757.54,408.33 743.15,440.01 726.72,471.37 C709.49,502.24 690.09,532.51 669.39,561.29 C648.15,589.54 625.79,616.11 603.46,640.44 C580.62,664.12 557.87,685.69 536.54,704.40 C514.89,722.64 494.75,738.41 477.25,751.24 C459.52,763.63 444.68,773.40 433.68,780.15 C439.33,768.68 447.24,752.84 456.67,733.81 C465.78,714.67 476.19,692.28 487.48,667.56 C498.20,642.77 509.54,615.68 521.21,587.28 C532.15,558.88 543.20,529.08 554.28,499.18 C564.61,469.03 574.90,438.63 585.17,409.06 C594.64,379.34 604.26,350.27 614.22,323.09 Z",
        ),
        Piece(
            Group.CARROT, fill = 0xFF6FB07C, stroke = null, width = 0.00f,
            path = "M664.02,320.78 C716.23,256.56 672.97,135.64 599.01,92.56 C558.86,168.15 585.82,293.71 664.02,320.78 Z",
        ),
        Piece(
            Group.CARROT, fill = 0xFF6FB07C, stroke = null, width = 0.00f,
            path = "M690.88,329.56 C769.98,353.90 865.88,268.50 878.13,183.79 C793,174.87 686.68,246.90 690.88,329.56 Z",
        ),
        Piece(
            Group.CARROT, fill = 0xFF8CC795, stroke = null, width = 0.00f,
            path = "M681.84,311.74 C767.06,280.15 805.97,132.38 769.61,43.22 C687.60,93.69 631.73,235.92 681.84,311.74 Z",
        ),
        Piece(
            Group.CARROT, fill = 0xFFE07A2F, stroke = null, width = 0.00f,
            path = "M596.14,309.53 C598.49,302.69 604.72,298.54 613.39,296.38 C622.17,294.26 633.39,294.12 645.65,295.52 C657.95,296.80 671.37,299.76 684.37,304.01 C697.40,308.15 709.94,313.44 720.73,319.70 C731.41,325.92 740.25,333.09 745.79,340.49 C751.27,348.11 753.46,355.96 750.72,363.62 C734.22,408.28 713.76,453.42 690.25,497.69 C665.13,541.08 637.11,583.16 607.51,622.82 C576.43,661.16 544.01,697.05 511.65,729.51 C478.42,760.61 445.56,788.39 414.65,812.41 C383.16,835.28 354.01,854.64 328.83,870.19 C303.37,885.17 282.03,896.62 266.39,904.47 C277.53,891.11 292.86,872.58 311.06,850 C328.65,827.09 348.83,799.93 370.52,769.57 C391.14,738.86 412.98,704.75 435.04,668.56 C455.73,631.81 476.54,592.85 496.79,553.10 C515.46,512.72 533.58,471.45 550.82,430.72 C566.59,389.39 581.60,348.53 596.14,309.53 Z",
        ),
        Piece(
            Group.CARROT, fill = null, stroke = 0xFFF2A04E, width = 26.22f,
            path = "M626.54,345.98 L620.56,362.09 L614.48,378.17 L608.21,394.08 L601.69,410.02 L595.06,425.92 L588.26,441.65 L581.31,457.45 L574.08,473.03 L566.84,488.62 L559.25,504.21 L551.48,519.62 L543.74,534.92 L535.54,550.19 L527.23,565.43 L518.85,580.52 L510.15,595.51 L501.34,610.46 L492.42,625.38 L483.11,640.05 L473.69,654.69 L464.20,669.18 L454.35,683.67 L444.35,697.88 L434.22,712.16",
        ),
        Piece(
            Group.CARROT, fill = null, stroke = 0xFFB0561A, width = 15.93f,
            path = "M550.05,458.17 Q564.26,473.98 585.32,476.11",
        ),
        Piece(
            Group.CARROT, fill = null, stroke = 0xFFB0561A, width = 15.93f,
            path = "M583.12,637.79 Q564.70,635.57 555.53,619.62",
        ),
        Piece(
            Group.CARROT, fill = null, stroke = 0xFFB0561A, width = 15.93f,
            path = "M428.42,697.90 Q432.35,711.32 446.26,712.77",
        ),
    )
}
