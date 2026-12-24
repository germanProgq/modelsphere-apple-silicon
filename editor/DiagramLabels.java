package org.modelsphere.sms.be.graphic;

import org.modelsphere.jack.baseDb.db.DbException;
import org.modelsphere.jack.baseDb.db.DbObject;
import org.modelsphere.sms.be.db.DbBEDiagram;
import org.modelsphere.sms.be.db.DbBEUseCase;
import org.modelsphere.sms.db.DbSMSGraphicalObject;

final class DiagramLabels {
    private static final String NAME_ONLY = "DFD без нумерации";
    private DiagramLabels() {}

    static String copySuffix(String suffix, DbSMSGraphicalObject view) throws DbException {
        if (suffix == null) return null;
        DbObject parent = view.getComposite();
        if (!(parent instanceof DbBEDiagram)) return suffix;
        DbObject context = parent.getComposite();
        if (!(context instanceof DbBEUseCase)) return suffix;
        return NAME_ONLY.equals(((DbBEUseCase)context).getAlias()) ? null : suffix;
    }
}
