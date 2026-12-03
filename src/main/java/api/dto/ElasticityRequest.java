package api.dto;

public record ElasticityRequest(double[] prices, double[] quantities) {
    public ElasticityRequest {
        prices = prices == null ? null : prices.clone();
        quantities = quantities == null ? null : quantities.clone();
    }
    @Override public double[] prices() { return prices == null ? null : prices.clone(); }
    @Override public double[] quantities() { return quantities == null ? null : quantities.clone(); }
}
