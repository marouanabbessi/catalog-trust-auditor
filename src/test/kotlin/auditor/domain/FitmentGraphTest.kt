package auditor.domain

import auditor.domain.fitment.FitmentClaim
import auditor.domain.fitment.FitmentDecision
import auditor.domain.fitment.FitmentEdge
import auditor.domain.fitment.FitmentGraph
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class FitmentGraphTest {
    private val edges = listOf(
        FitmentEdge(
            productId = "BP-42",
            year = 2015,
            make = "Volkswagen",
            model = "Golf VII",
            engine = "2.0 TDI",
            position = "front",
            source = "manufacturer sheet",
        ),
        FitmentEdge(
            productId = "BP-43",
            year = 2015,
            make = "Volkswagen",
            model = "Golf VII",
            engine = "2.0 TDI",
            position = "front",
            source = null,
        ),
        FitmentEdge(
            productId = "BP-46",
            year = 2015,
            make = "Volkswagen",
            model = "Golf VI",
            engine = "2.0 TDI",
            position = "front",
            source = "manufacturer sheet",
        ),
    )
    private val graph = FitmentGraph(edges)

    @Test
    fun `answers FITS with the covering edge cited`() {
        val decision = graph.evaluate(
            FitmentClaim("BP-42", 2015, "Volkswagen", "Golf VII", "2.0 TDI", "front"),
        )
        val fits = assertIs<FitmentDecision.Fits>(decision)
        assertEquals("manufacturer sheet", fits.edge.source)
    }

    @Test
    fun `answers FITS when the claim omits dimensions the edge covers`() {
        val decision = graph.evaluate(FitmentClaim("BP-42", model = "Golf VII"))
        assertIs<FitmentDecision.Fits>(decision)
    }

    @Test
    fun `answers UNKNOWN when the part has no edges`() {
        val decision = graph.evaluate(FitmentClaim("BP-45", 2015, "Volkswagen", "Golf VII"))
        val unknown = assertIs<FitmentDecision.Unknown>(decision)
        assertEquals("part", unknown.missing)
    }

    @Test
    fun `answers UNKNOWN with the missing year`() {
        val decision = graph.evaluate(FitmentClaim("BP-42", year = 2016))
        val unknown = assertIs<FitmentDecision.Unknown>(decision)
        assertEquals("year", unknown.missing)
    }

    @Test
    fun `answers UNKNOWN with the missing make`() {
        val decision = graph.evaluate(FitmentClaim("BP-42", year = 2015, make = "Audi"))
        val unknown = assertIs<FitmentDecision.Unknown>(decision)
        assertEquals("make", unknown.missing)
    }

    @Test
    fun `answers UNKNOWN with the missing model`() {
        val decision = graph.evaluate(
            FitmentClaim("BP-46", 2015, "Volkswagen", "Golf VII"),
        )
        val unknown = assertIs<FitmentDecision.Unknown>(decision)
        assertEquals("model", unknown.missing)
    }

    @Test
    fun `answers UNKNOWN with the missing engine`() {
        val decision = graph.evaluate(
            FitmentClaim("BP-42", 2015, "Volkswagen", "Golf VII", engine = "1.4 TSI"),
        )
        val unknown = assertIs<FitmentDecision.Unknown>(decision)
        assertEquals("engine", unknown.missing)
    }

    @Test
    fun `answers UNKNOWN with the missing position`() {
        val decision = graph.evaluate(
            FitmentClaim("BP-42", 2015, "Volkswagen", "Golf VII", "2.0 TDI", position = "rear"),
        )
        val unknown = assertIs<FitmentDecision.Unknown>(decision)
        assertEquals("position", unknown.missing)
    }

    @Test
    fun `answers UNKNOWN when the matching edge has no provenance`() {
        val decision = graph.evaluate(
            FitmentClaim("BP-43", 2015, "Volkswagen", "Golf VII", "2.0 TDI", "front"),
        )
        val unknown = assertIs<FitmentDecision.Unknown>(decision)
        assertEquals("source", unknown.missing)
    }

    @Test
    fun `matches text dimensions case-insensitively`() {
        val decision = graph.evaluate(
            FitmentClaim("BP-42", 2015, "volkswagen", "GOLF VII", "2.0 tdi", "FRONT"),
        )
        assertIs<FitmentDecision.Fits>(decision)
    }
}
