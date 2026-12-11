package stochastik.domain.experiment;

import java.util.List;

public interface ExperimentEngine {

    String experimentId();

    void applyTrial(TrialInput input);

    ExperimentMetrics computeMetrics();

    List<String> toCsvRows();
}