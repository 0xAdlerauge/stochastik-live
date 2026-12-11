package stochastik.web;

import stochastik.domain.session.ExperimentSpec;

import java.util.List;

public record CreateSessionRequest(
        String experimentId,
        Double parameter,
        List<String> items,
        Boolean withReplacement,
        Long seed
) {
    public ExperimentSpec toSpec() {
        String id = (experimentId == null || experimentId.isBlank()) ? "coin-flip" : experimentId.trim();
        double param = (parameter == null) ? 0.5 : parameter;
        boolean replace = (withReplacement == null) || withReplacement;
        List<String> urnItems = (items == null || items.isEmpty())
                ? List.of("1", "2", "3", "4", "5", "6")
                : items;

        return new ExperimentSpec(id, param, urnItems, replace);
    }
}