package com.h2ok.prannsss.app.di;

import com.h2ok.prannsss.app.domain.report.ReportLabels;
import com.h2ok.prannsss.app.ui.owner.reports.CacheCsvExporter;
import com.h2ok.prannsss.app.ui.owner.reports.CsvExporter;
import com.h2ok.prannsss.app.ui.owner.reports.ResourceReportLabels;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

/** Binds the report export collaborators. */
@Module
@InstallIn(SingletonComponent.class)
public abstract class ReportsModule {

    /** Binds the labels used in the CSV. */
    @Binds
    abstract ReportLabels bindReportLabels(ResourceReportLabels impl);

    /** Binds the exporter that writes to the cache folder. */
    @Binds
    abstract CsvExporter bindCsvExporter(CacheCsvExporter impl);
}
