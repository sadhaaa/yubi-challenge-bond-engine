package api.dto;

public record ElasticityResponse(String status, double alpha, double elasticity, double rSquared, int observationCount) { }
