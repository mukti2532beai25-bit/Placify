import com.placement.service.AnalyticsService;

public class TestAnalytics {

    public static void main(String[] args) throws Exception {

        AnalyticsService analytics = new AnalyticsService();

        System.out.println("===== COMPANY OFFER RATES =====");
        System.out.println(analytics.getCompanyOfferRates());

        System.out.println("\n===== TOUGHEST INTERVIEW ROUNDS =====");
        System.out.println(analytics.getToughestRounds());

        System.out.println("\n===== OVERALL PLACEMENT STATISTICS =====");
        System.out.println(analytics.getOverallPlacementStatistics());
    }
}