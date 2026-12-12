"""Offline smoke check for the trained spaCy pipelines in the Docker image."""
import sys
from agents.trainer import assess

SAMPLES = {
    'en': [
        'Nevertheless, policymakers who advocate comprehensive reform should acknowledge that public institutions may struggle to implement measures whose long-term consequences remain difficult to predict.',
        'Whereas technological innovation can improve productivity, its benefits are unlikely to be distributed equitably unless organisations establish safeguards that address persistent structural inequalities.',
        'Furthermore, any proposal that appears economically feasible deserves careful scrutiny because assumptions underlying the analysis may overlook social costs that researchers have not quantified.',
    ],
    'es': [
        'No obstante, quienes defienden una reforma integral deberían reconocer que las instituciones públicas pueden tener dificultades para aplicar medidas cuyas consecuencias resultan difíciles de prever.',
        'Si bien la innovación tecnológica puede mejorar la productividad, sus beneficios no se distribuirán equitativamente a menos que las organizaciones establezcan mecanismos que reduzcan las desigualdades estructurales.',
        'Asimismo, cualquier propuesta que parezca económicamente viable merece un examen minucioso, dado que las hipótesis del análisis podrían omitir costes sociales que los investigadores aún no han cuantificado.',
    ],
    'de': [
        'Gleichwohl sollten Entscheidungsträger, die umfassende Reformen befürworten, berücksichtigen, dass öffentliche Einrichtungen möglicherweise Schwierigkeiten haben, Maßnahmen umzusetzen, deren langfristige Auswirkungen sich nur schwer abschätzen lassen.',
        'Wenngleich technologische Innovationen die Produktivität steigern können, dürften ihre Vorteile ungleich verteilt bleiben, sofern Unternehmen keine Vorkehrungen treffen, die strukturelle Ungleichheiten wirksam abbauen.',
        'Darüber hinaus verdient jeder Vorschlag, der wirtschaftlich tragfähig erscheint, eine gründliche Prüfung, weil die zugrunde liegenden Annahmen gesellschaftliche Kosten außer Acht lassen könnten, die bislang kaum untersucht wurden.',
    ],
}


def main():
    failures = 0
    for language, samples in SAMPLES.items():
        result = assess(language, samples)
        f = result['features']
        ok = f['trained_pipeline'] and result['level'] == 'C1' and result['provisional']
        print(f"{'PASS' if ok else 'FAIL'} {language}: {result['level']} (provisional), features={f}")
        failures += not ok
    return 1 if failures else 0


if __name__ == '__main__':
    sys.exit(main())
