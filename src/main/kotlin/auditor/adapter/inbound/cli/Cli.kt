package auditor.adapter.inbound.cli

import auditor.adapter.inbound.mcp.CatalogTools
import auditor.adapter.inbound.mcp.McpServer
import auditor.adapter.outbound.report.PercentFormat
import auditor.application.error.InputException
import auditor.application.usecase.AuditCatalogUseCase
import auditor.config.AppConfig
import auditor.domain.enrichment.EvidenceStatus
import auditor.domain.model.Verdict
import java.io.IOException
import java.io.InputStream
import java.io.PrintStream
import java.nio.file.Path

object Cli {
    private val USAGE = """
Usage: catalog-trust-auditor --catalog <file> --channels <file> [options]

Options:
  --catalog <file>        Catalog file (.csv, .json or .jsonl)
  --channels <file>       Channel rules JSON file
  --enrichment <file>     Enrichment evidence JSON file (optional)
  --fitment <file>        Fitment graph JSON file (optional)
  --feed <file>           Feed fields JSON file (optional)
  --feed-schema <file>    Feed schema JSON file (optional)
  --out <dir>             Output directory (default: out)
  --format <list>         Comma-separated formats: json, csv, html, or all (default: all)
  --mcp                   Run as an MCP server over stdio (JSON-RPC 2.0) instead of writing reports
  --help                  Show this help

Exit codes:
  0  all product × channel checks passed
  1  at least one product × channel check failed
  2  invalid arguments or input
""".trimIndent()

    fun run(
        args: Array<String>,
        out: PrintStream,
        err: PrintStream,
        useCase: AuditCatalogUseCase = AppConfig.useCase(),
        input: InputStream = System.`in`,
    ): Int {
        val options = try {
            parse(args)
        } catch (error: CliException) {
            err.println("error: ${error.message}")
            err.println(USAGE)
            return 2
        }
        if (options.help) {
            out.println(USAGE)
            return 0
        }
        val catalogPath = options.catalog ?: run {
            err.println("error: --catalog is required")
            err.println(USAGE)
            return 2
        }
        val channelsPath = options.channels ?: run {
            err.println("error: --channels is required")
            err.println(USAGE)
            return 2
        }
        if (options.mcp) {
            return runMcp(options, catalogPath, channelsPath, input, out, err)
        }
        val result = try {
            useCase.execute(
                catalogPath = catalogPath,
                channelsPath = channelsPath,
                outputDir = options.out,
                formats = options.formats,
                enrichmentPath = options.enrichment,
                fitmentPath = options.fitment,
                feedPath = options.feed,
                feedSchemaPath = options.feedSchema,
            )
        } catch (error: InputException) {
            err.println("error: ${error.message}")
            return 2
        } catch (error: IOException) {
            err.println("error: could not write reports: ${error.message}")
            return 2
        } catch (error: Exception) {
            err.println("error: unexpected failure: ${error.message}")
            error.printStackTrace(err)
            return 2
        }
        val report = result.report
        val failed = report.results.count { it.verdict == Verdict.NO_GO }
        val productCount = report.results.map { it.productId }.distinct().size
        out.println("Catalog: ${report.catalog}")
        out.println("Products: $productCount")
        out.println("Channels: ${report.channels.size}")
        out.println("Results: ${report.results.size} (GO ${report.results.size - failed}, NO-GO $failed)")
        out.println("Scorecard:")
        report.scorecard.forEach { row ->
            out.println("  ${row.channelId}: ${row.passed}/${row.total} (${PercentFormat.format(row.passRate)})")
        }
        if (report.evidence.isNotEmpty()) {
            val accepted = report.evidence.count { it.status == EvidenceStatus.ACCEPTED }
            val rejected = report.evidence.size - accepted
            out.println("Evidence: $accepted accepted, $rejected rejected")
        }
        if (report.feed.isNotEmpty()) {
            val valid = report.feed.count { it.valid }
            val invalid = report.feed.size - valid
            out.println("Feed: $valid valid, $invalid invalid")
        }
        out.println("Wrote: ${result.writtenPaths.joinToString(", ")}")
        return if (failed > 0) 1 else 0
    }

    private fun runMcp(
        options: Options,
        catalogPath: Path,
        channelsPath: Path,
        input: InputStream,
        out: PrintStream,
        err: PrintStream,
    ): Int {
        val tools = try {
            CatalogTools.load(
                catalogPath = catalogPath,
                channelsPath = channelsPath,
                enrichmentPath = options.enrichment,
                fitmentPath = options.fitment,
                feedPath = options.feed,
                feedSchemaPath = options.feedSchema,
            )
        } catch (error: InputException) {
            err.println("error: ${error.message}")
            return 2
        } catch (error: IOException) {
            err.println("error: could not read input: ${error.message}")
            return 2
        }
        return McpServer(tools).run(input, out, err)
    }

    private data class Options(
        val catalog: Path? = null,
        val channels: Path? = null,
        val enrichment: Path? = null,
        val fitment: Path? = null,
        val feed: Path? = null,
        val feedSchema: Path? = null,
        val out: Path = Path.of("out"),
        val formats: List<String> = listOf("json", "csv", "html"),
        val mcp: Boolean = false,
        val help: Boolean = false,
    )

    private class CliException(message: String) : RuntimeException(message)

    private fun parse(args: Array<String>): Options {
        var catalog: Path? = null
        var channels: Path? = null
        var enrichment: Path? = null
        var fitment: Path? = null
        var feed: Path? = null
        var feedSchema: Path? = null
        var out = Path.of("out")
        var formats = listOf("json", "csv", "html")
        var mcp = false
        var help = false
        var index = 0
        while (index < args.size) {
            when (val arg = args[index]) {
                "--help", "-h" -> help = true
                "--mcp" -> mcp = true
                "--catalog" -> {
                    catalog = Path.of(requireValue(args, index, arg))
                    index++
                }
                "--channels" -> {
                    channels = Path.of(requireValue(args, index, arg))
                    index++
                }
                "--enrichment" -> {
                    enrichment = Path.of(requireValue(args, index, arg))
                    index++
                }
                "--fitment" -> {
                    fitment = Path.of(requireValue(args, index, arg))
                    index++
                }
                "--feed" -> {
                    feed = Path.of(requireValue(args, index, arg))
                    index++
                }
                "--feed-schema" -> {
                    feedSchema = Path.of(requireValue(args, index, arg))
                    index++
                }
                "--out" -> {
                    out = Path.of(requireValue(args, index, arg))
                    index++
                }
                "--format" -> {
                    val value = requireValue(args, index, arg)
                    formats = parseFormats(value)
                    index++
                }
                else -> throw CliException("unknown option: $arg")
            }
            index++
        }
        return Options(
            catalog = catalog,
            channels = channels,
            enrichment = enrichment,
            fitment = fitment,
            feed = feed,
            feedSchema = feedSchema,
            out = out,
            formats = formats,
            mcp = mcp,
            help = help,
        )
    }

    private fun requireValue(args: Array<String>, index: Int, option: String): String {
        if (index + 1 >= args.size) throw CliException("$option requires a value")
        return args[index + 1]
    }

    private fun parseFormats(value: String): List<String> {
        val formats = value.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (formats.isEmpty()) throw CliException("--format requires at least one format")
        val allowed = setOf("json", "csv", "html", "all")
        val unknown = formats.filterNot { it in allowed }
        if (unknown.isNotEmpty()) throw CliException("unknown format(s): ${unknown.joinToString(", ")}")
        if ("all" in formats) return listOf("json", "csv", "html")
        return formats.distinct()
    }
}
