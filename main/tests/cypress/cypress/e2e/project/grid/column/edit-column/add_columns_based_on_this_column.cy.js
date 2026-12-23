describe(__filename, function () {
  function openFilteredColumnDialog() {
    cy.loadAndVisitProject([['Fruit'], ['Apple'], ['Pear']]);
    cy.columnActionClick('Fruit', ['Text filter']);
    cy.get('.input-container > input').type('Pear');
    cy.get('#summary-bar').should('contain', '1 matching');
    cy.columnActionClick('Fruit', ['Edit column', 'Add column based on this column…']);
    cy.get('.dialog-body').should('contain', 'Only matching rows');
  }

  it('Can cancel or keep the current filter when adding a column', function () {
    openFilteredColumnDialog();
    cy.get('[bind="rememberChoice"]').should('not.be.checked').check();
    cy.contains('.dialog-footer button', 'Cancel').click();
    cy.get('.dialog-container').should('not.exist');
    cy.get('#summary-bar').should('contain', '1 matching');
    cy.columnActionClick('Fruit', ['Edit column', 'Add column based on this column…']);
    cy.get('[bind="rememberChoice"]').should('not.be.checked');
    cy.contains('button', 'Keep filters and continue').click();
    cy.get('[bind="forgetChoice"]').should('not.be.visible');
    cy.get('input[bind="columnNameInput"]').type('Copy');
    cy.confirmDialogPanel();
    cy.assertCellEquals(0, 'Copy', 'Pear');
    cy.get('[bind="resetLink"]').click();
    cy.assertCellEquals(0, 'Copy', null);
    cy.assertCellEquals(1, 'Copy', 'Pear');
  });

  it('Remembers keeping filters and can restore the warning', function () {
    openFilteredColumnDialog();
    cy.contains('label', 'Remember my choice').click();
    cy.contains('button', 'Keep filters and continue').click();
    cy.contains('.dialog-footer button', 'Cancel').click();

    cy.columnActionClick('Fruit', ['Edit column', 'Add column based on this column…']);
    cy.get('#expression-preview-tabs-preview').should('contain', 'Pear').and('not.contain', 'Apple');
    cy.contains('button', 'Ask me next time').click();
    cy.contains('.dialog-footer button', 'Cancel').click();
    cy.columnActionClick('Fruit', ['Edit column', 'Add column based on this column…']);
    cy.get('[bind="rememberChoice"]').should('not.be.checked');
  });

  it('Remembers resetting filters after a reload and limits the choice to this project', function () {
    openFilteredColumnDialog();
    cy.get('[bind="rememberChoice"]').check();
    cy.contains('button', 'Reset all filters and continue').click();
    cy.contains('.dialog-footer button', 'Cancel').click();
    cy.reload();
    cy.waitForProjectTable();
    cy.columnActionClick('Fruit', ['Text filter']);
    cy.get('.input-container > input').first().type('Pear');
    cy.get('#summary-bar').should('contain', '1 matching');
    cy.columnActionClick('Fruit', ['Edit column', 'Add column based on this column…']);
    cy.get('#expression-preview-tabs-preview').should('contain', 'Apple').and('contain', 'Pear');
    cy.contains('button', 'Ask me next time').should('be.visible');
    cy.contains('.dialog-footer button', 'Cancel').click();

    openFilteredColumnDialog();
    cy.get('[bind="rememberChoice"]').should('not.be.checked');
  });

  it('Refreshes the preview after resetting filters and fills all rows', function () {
    openFilteredColumnDialog();
    cy.contains('button', 'Reset all filters and continue').click();
    cy.get('#expression-preview-tabs-preview').should('contain', 'Apple').and('contain', 'Pear');
    cy.get('input[bind="columnNameInput"]').type('Copy');
    cy.confirmDialogPanel();
    cy.assertCellEquals(0, 'Copy', 'Apple');
    cy.assertCellEquals(1, 'Copy', 'Pear');
  });

  it('Ensure new column is added based on previous column in GREL', function () {
    cy.loadAndVisitProject('food.mini');

    cy.columnActionClick('Shrt_Desc', ['Edit column', 'Add column based on this column…']);
    cy.waitForDialogPanel();

    cy.get('input[bind="columnNameInput"]').type('Test_GREL_toLower');
    cy.typeExpression('value.toLowercase()');
    cy.get('.expression-preview-table-wrapper tr:nth-child(2) td:last-child').should('to.contain', 'butter,with salt');
    cy.confirmDialogPanel();

    cy.assertCellEquals(0, 'Test_GREL_toLower', 'butter,with salt');
    cy.assertCellEquals(1, 'Test_GREL_toLower', 'butter,whipped,with salt');
  });
  it('Ensure new column is added based on previous column in Python', function () {
    cy.loadAndVisitProject('food.mini');

    cy.columnActionClick('Shrt_Desc', ['Edit column', 'Add column based on this column…']);
    cy.waitForDialogPanel();

    cy.get('input[bind="columnNameInput"]').type('Test_Python_toLower');

    cy.get('textarea.expression-preview-code').clear();
    cy.selectPython();
    cy.typeExpression('return value.lower()');
    cy.get('.expression-preview-table-wrapper tr:nth-child(2) td:last-child').should('to.contain', 'butter,with salt');
    cy.confirmDialogPanel();

    cy.assertCellEquals(0, 'Test_Python_toLower', 'butter,with salt');
    cy.assertCellEquals(1, 'Test_Python_toLower', 'butter,whipped,with salt');
  });
  it('Ensure new column is added based on previous column in Clojure', function () {
    cy.loadAndVisitProject('food.mini');

    cy.columnActionClick('Shrt_Desc', ['Edit column', 'Add column based on this column…']);
    cy.waitForDialogPanel();

    cy.get('input[bind="columnNameInput"]').type('Test_Clojure_toLower');
    cy.selectClojure();
    cy.typeExpression('(.. value (toLowerCase) )');
    cy.get('.expression-preview-table-wrapper tr:nth-child(2) td:last-child').should('to.contain', 'butter,with salt');
    cy.confirmDialogPanel();

    cy.assertCellEquals(0, 'Test_Clojure_toLower', 'butter,with salt');
    cy.assertCellEquals(1, 'Test_Clojure_toLower', 'butter,whipped,with salt');
  });
});
