package tn.minierp.analytics.grpc;

import io.grpc.Status;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tn.minierp.analytics.grpc.v1.*;
import tn.minierp.analytics.dto.AiDtos;
import tn.minierp.analytics.exception.BusinessException;
import tn.minierp.analytics.service.AiAnalyticsService;
import tn.minierp.analytics.service.AnalyticsService;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Serveur gRPC d'analytics-service (port 9095), implémentation du contrat analytics.proto.
 * - RecordSale, GetSalesReport : RPC unaires
 * - StreamDailySales : RPC en streaming serveur (chiffre d'affaires du jour en direct)
 * - ForecastSales, DetectAnomalies : RPC unaires de la partie IA (même logique que l'API REST /api/v1/analytics/ai)
 */
@GrpcService
public class AnalyticsGrpcService extends AnalyticsServiceGrpc.AnalyticsServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsGrpcService.class);

    private final AnalyticsService analytics;
    private final DailySalesBroadcaster broadcaster;
    private final AiAnalyticsService ai;

    private final tn.minierp.analytics.service.ProductInsightsService insights;

    public AnalyticsGrpcService(AnalyticsService analytics, DailySalesBroadcaster broadcaster, AiAnalyticsService ai,
                                tn.minierp.analytics.service.ProductInsightsService insights) {
        this.insights = insights;
        this.analytics = analytics;
        this.broadcaster = broadcaster;
        this.ai = ai;
    }

    @Override
    public void recordSale(SaleRecord req, StreamObserver<RecordAck> out) {
        try {
            if (req.getSaleId() <= 0) {
                throw new IllegalArgumentException("sale_id doit être positif");
            }
            Instant date = req.getSaleDate().isBlank() ? Instant.now() : Instant.parse(req.getSaleDate());
            if (req.getCancelled()) {
                analytics.remove(req.getSaleId());
                log.info("RecordSale : vente {} ({}) annulée, retirée des statistiques", req.getSaleId(), req.getInvoiceNumber());
                out.onNext(RecordAck.newBuilder().setRecorded(true).build());
                out.onCompleted();
                LocalDate day = analytics.dayOf(date);
                if (broadcaster.hasSubscribers(day)) {
                    broadcaster.publish(day, daily(day));
                }
                return;
            }
            analytics.record(req.getSaleId(), req.getInvoiceNumber(), money(req.getTotalHt()),
                    money(req.getTotalTva()), money(req.getTotalTtc()), date);
            if (req.getLinesCount() > 0) {
                analytics.recordLines(req.getSaleId(), req.getLinesList().stream()
                        .map(l -> new AnalyticsService.Line(l.getProductId(), l.getProductName(), l.getQuantity()))
                        .toList(), date);
            }
            log.info("RecordSale : vente {} ({}) enregistrée, TTC {}", req.getSaleId(), req.getInvoiceNumber(),
                    req.getTotalTtc());
            out.onNext(RecordAck.newBuilder().setRecorded(true).build());
            out.onCompleted();
            LocalDate day = analytics.dayOf(date);
            if (broadcaster.hasSubscribers(day)) {
                broadcaster.publish(day, daily(day));   // mise à jour en direct des tableaux de bord
            }
        } catch (IllegalArgumentException | DateTimeParseException e) {
            out.onError(Status.INVALID_ARGUMENT.withDescription("Données de vente invalides : " + e.getMessage())
                    .asRuntimeException());
        }
    }

    @Override
    public void getSalesReport(ReportRequest req, StreamObserver<SalesReport> out) {
        try {
            LocalDate from = req.getFromDate().isBlank() ? analytics.today() : LocalDate.parse(req.getFromDate());
            LocalDate to = req.getToDate().isBlank() ? from : LocalDate.parse(req.getToDate());
            if (to.isBefore(from)) {
                throw new IllegalArgumentException("to_date est avant from_date");
            }
            AnalyticsService.Report r = analytics.report(from, to);
            out.onNext(SalesReport.newBuilder()
                    .setSalesCount(r.salesCount())
                    .setRevenueHt(r.revenueHt().toPlainString())
                    .setVatCollected(r.vatCollected().toPlainString())
                    .setRevenueTtc(r.revenueTtc().toPlainString())
                    .build());
            out.onCompleted();
        } catch (IllegalArgumentException | DateTimeParseException e) {
            out.onError(Status.INVALID_ARGUMENT.withDescription("Dates invalides (format AAAA-MM-JJ) : " + e.getMessage())
                    .asRuntimeException());
        }
    }

    /** Envoie le total du jour tout de suite, puis un nouveau total après chaque vente. Le flux reste ouvert. */
    @Override
    public void streamDailySales(DailySalesRequest req, StreamObserver<DailySales> out) {
        LocalDate day;
        try {
            day = req.getDate().isBlank() ? analytics.today() : LocalDate.parse(req.getDate());
        } catch (DateTimeParseException e) {
            out.onError(Status.INVALID_ARGUMENT.withDescription("Date invalide (format AAAA-MM-JJ)").asRuntimeException());
            return;
        }
        ServerCallStreamObserver<DailySales> stream = (ServerCallStreamObserver<DailySales>) out;
        stream.onNext(daily(day));
        broadcaster.subscribe(stream, day);
    }

    // ============================== Partie IA ==============================

    @Override
    public void forecastSales(ForecastRequest req, StreamObserver<ForecastResponse> out) {
        try {
            int horizon = req.getHorizonDays() == 0 ? 7 : req.getHorizonDays();
            int history = req.getHistoryDays() == 0 ? 60 : req.getHistoryDays();
            AiDtos.ForecastResponse f = ai.forecast(horizon, history);
            ForecastResponse.Builder res = ForecastResponse.newBuilder()
                    .setTotalPredictedTtc(f.totalPredictedTtc().toPlainString())
                    .setTrendPerDayTtc(f.trendPerDayTtc().toPlainString())
                    .setR2(f.r2())
                    .setBacktestErrorPercent(f.backtestErrorPercent() == null ? -1 : f.backtestErrorPercent())
                    .setMethod(f.method());
            f.points().forEach(p -> res.addPoints(ForecastPoint.newBuilder()
                    .setDate(p.date().toString())
                    .setPredictedTtc(p.predictedTtc().toPlainString())
                    .setLowerTtc(p.lowerTtc().toPlainString())
                    .setUpperTtc(p.upperTtc().toPlainString())));
            out.onNext(res.build());
            out.onCompleted();
        } catch (BusinessException e) {
            out.onError(toStatus(e).asRuntimeException());
        }
    }

    @Override
    public void detectAnomalies(AnomalyRequest req, StreamObserver<AnomalyResponse> out) {
        try {
            LocalDate from = req.getFromDate().isBlank() ? null : LocalDate.parse(req.getFromDate());
            LocalDate to = req.getToDate().isBlank() ? null : LocalDate.parse(req.getToDate());
            double threshold = req.getThreshold() == 0 ? 3.5 : req.getThreshold();
            AiDtos.AnomalyResponse r = ai.anomalies(from, to, threshold);
            AnomalyResponse.Builder res = AnomalyResponse.newBuilder()
                    .setMedianDailyTtc(r.medianDailyTtc().toPlainString())
                    .setDaysAnalysed(r.daysAnalysed());
            r.anomalousDays().forEach(a -> res.addAnomalies(Anomaly.newBuilder()
                    .setDate(a.label())
                    .setValueTtc(a.valueTtc().toPlainString())
                    .setScore(a.score())
                    .setDirection(a.direction())));
            out.onNext(res.build());
            out.onCompleted();
        } catch (DateTimeParseException e) {
            out.onError(Status.INVALID_ARGUMENT.withDescription("Date invalide (format AAAA-MM-JJ)").asRuntimeException());
        } catch (BusinessException e) {
            out.onError(toStatus(e).asRuntimeException());
        }
    }

    @Override
    public void suggestRestock(RestockRequest req, StreamObserver<RestockResponse> out) {
        try {
            var r = insights.restock(req.getHistoryDays(), req.getCoverDays());
            RestockResponse.Builder res = RestockResponse.newBuilder();
            r.suggestions().forEach(s -> res.addSuggestions(RestockSuggestion.newBuilder()
                    .setProductId(s.productId()).setName(s.name())
                    .setStockQuantity(s.stockQuantity()).setMinStockLevel(s.minStockLevel())
                    .setDailyVelocity(s.dailyVelocity().toPlainString())
                    .setDaysLeft(s.daysLeft() == null ? -1 : s.daysLeft())
                    .setStockoutDate(s.stockoutDate() == null ? "" : s.stockoutDate().toString())
                    .setSuggestedQuantity(s.suggestedQuantity())));
            out.onNext(res.build());
            out.onCompleted();
        } catch (BusinessException e) {
            out.onError(toStatus(e).asRuntimeException());
        }
    }

    @Override
    public void recommendProducts(RecommendRequest req, StreamObserver<RecommendResponse> out) {
        if (req.getProductId() <= 0) {
            out.onError(Status.INVALID_ARGUMENT.withDescription("product_id doit être positif").asRuntimeException());
            return;
        }
        var r = insights.recommend(req.getProductId(), req.getLimit());
        RecommendResponse.Builder res = RecommendResponse.newBuilder();
        r.products().forEach(p -> res.addProducts(Recommendation.newBuilder()
                .setProductId(p.productId()).setName(p.name() == null ? "" : p.name())
                .setTimesBoughtTogether(p.timesBoughtTogether())));
        out.onNext(res.build());
        out.onCompleted();
    }

    /** Même erreur métier, deux protocoles : 400 → INVALID_ARGUMENT, 422 → FAILED_PRECONDITION. */
    private static Status toStatus(BusinessException e) {
        Status status = switch (e.getStatus()) {
            case BAD_REQUEST -> Status.INVALID_ARGUMENT;
            case UNPROCESSABLE_ENTITY -> Status.FAILED_PRECONDITION;
            case SERVICE_UNAVAILABLE -> Status.UNAVAILABLE;
            default -> Status.INTERNAL;
        };
        return status.withDescription(e.getMessage());
    }

    private DailySales daily(LocalDate day) {
        AnalyticsService.Report r = analytics.report(day, day);
        return DailySales.newBuilder()
                .setDate(day.toString())
                .setSalesCount(r.salesCount())
                .setRevenueTtc(r.revenueTtc().toPlainString())
                .build();
    }

    private static BigDecimal money(String value) {
        return value == null || value.isBlank() ? BigDecimal.ZERO : new BigDecimal(value);
    }
}
