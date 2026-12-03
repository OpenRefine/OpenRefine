describe(__filename, function () {
  it('Ensure the Edit button is visible on mouse over a cell', function () {
    cy.loadAndVisitProject('food.mini');

    cy.getCell(1, 'Water').trigger('mouseover');
    cy.getCell(1, 'Water').find('.data-table-cell-edit').should('be.visible');
  });

  it('Opens the editor below the edited cell without covering its value', function () {
    cy.loadAndVisitProject('food.mini');
    cy.getCell(1, 'Shrt_Desc').as('cell');
    cy.get('@cell').trigger('mouseover');
    cy.get('@cell').find('.data-table-cell-edit').click();
    cy.get('.menu-container.data-table-cell-editor').should('exist');
    cy.get('.menu-container.data-table-cell-editor textarea').should('have.value', 'BUTTER,WHIPPED,WITH SALT');
    cy.get('@cell').then(($cell) => {
      cy.get('.menu-container.data-table-cell-editor').should(($editor) => {
        expect($editor[0].getBoundingClientRect().top).to.be.at.least($cell[0].getBoundingClientRect().bottom);
      });
    });
  });

  it('Test a simple edit', function () {
    cy.loadAndVisitProject('food.mini');
    cy.getCell(1, 'Shrt_Desc').as('cell');
    cy.get('@cell').trigger('mouseover');
    cy.get('@cell').find('.data-table-cell-edit').click();
    cy.get('.menu-container.data-table-cell-editor').should('exist');
    cy.get('.menu-container.data-table-cell-editor textarea').type('OpenRefine Testing');
    cy.get('.menu-container button[bind="okButton"]').click();
    // ensure value has been changed in the grid
    cy.get('.menu-container.data-table-cell-editor').should('not.exist');
    cy.assertCellEquals(1, 'Shrt_Desc', 'OpenRefine Testing');
  });

  it('Test a simple edit, using keyboard shortcut', function () {
    cy.loadAndVisitProject('food.mini');
    cy.getCell(1, 'Shrt_Desc').as('cell');
    cy.get('@cell').trigger('mouseover');
    cy.get('@cell').find('.data-table-cell-edit').click();
    cy.get('.menu-container.data-table-cell-editor').should('exist');
    cy.get('.menu-container.data-table-cell-editor textarea').as('textarea');
    cy.get('@textarea').type('OpenRefine Testing');
    cy.get('@textarea').type('{enter}');
    cy.get('.menu-container.data-table-cell-editor').should('not.exist');
    cy.assertCellEquals(1, 'Shrt_Desc', 'OpenRefine Testing');
  });

  it('Test the cancel button', function () {
    cy.loadAndVisitProject('food.mini');
    cy.getCell(1, 'Shrt_Desc').as('cell');
    cy.get('@cell').trigger('mouseover');
    cy.get('@cell').find('.data-table-cell-edit').click();
    cy.get('.menu-container.data-table-cell-editor').should('exist');
    cy.get('.menu-container.data-table-cell-editor textarea').type('OpenRefine Testing');
    cy.get('.menu-container button[bind="cancelButton"]').click();
    // ensure value has been changed in the grid
    cy.get('.menu-container.data-table-cell-editor').should('not.exist');
    cy.assertCellEquals(1, 'Shrt_Desc', 'BUTTER,WHIPPED,WITH SALT');
  });

  it('Test the cancel button, using keyboard shortcut', function () {
    cy.loadAndVisitProject('food.mini');
    cy.getCell(1, 'Shrt_Desc').as('cell');
    cy.get('@cell').trigger('mouseover');
    cy.get('@cell').find('.data-table-cell-edit').click();
    cy.get('.menu-container.data-table-cell-editor').should('exist');
    cy.get('.menu-container.data-table-cell-editor textarea').type('OpenRefine Testing');
    cy.get('body').type('{esc}');
    // ensure value has been changed in the grid
    cy.get('.menu-container.data-table-cell-editor').should('not.exist');
    cy.assertCellEquals(1, 'Shrt_Desc', 'BUTTER,WHIPPED,WITH SALT');
  });

  it('Test edit all identical cells', function () {
    cy.loadAndVisitProject('food.mini');
    cy.getCell(1, 'Water').as('cell');
    cy.get('@cell').trigger('mouseover');
    cy.get('@cell').find('.data-table-cell-edit').click();
    cy.get('.menu-container.data-table-cell-editor').should('exist');
    cy.get('.menu-container.data-table-cell-editor textarea').type(42);
    cy.get('.menu-container button[bind="okallButton"]').click();

    // ensure all values has been changed in the grid
    cy.get('.menu-container.data-table-cell-editor').should('not.exist');
    cy.get('#notification-container').should('be.visible').contains('Mass edit');
    cy.assertCellEquals(0, 'Water', '42');
    cy.assertCellEquals(1, 'Water', '42');
  });

  it('Test edit all identical cells, using the shortcut', function () {
    cy.loadAndVisitProject('food.mini');
    cy.getCell(1, 'Water').as('cell');
    cy.get('@cell').trigger('mouseover');
    cy.get('@cell').find('.data-table-cell-edit').click();
    cy.get('.menu-container.data-table-cell-editor').should('exist');
    cy.get('.menu-container.data-table-cell-editor textarea').as('textarea');
    cy.get('@textarea').type(42);
    cy.get('@textarea').type('{ctrl}{enter}');

    // ensure all values has been changed in the grid
    cy.get('.menu-container.data-table-cell-editor').should('not.exist');
    cy.get('#notification-container').should('be.visible').contains('Mass edit');
    cy.assertCellEquals(0, 'Water', '42');
    cy.assertCellEquals(1, 'Water', '42');
  });

  it('Test edit a cell to change String to Date data type', function () {
    cy.loadAndVisitProject('food.mini');
    cy.getCell(1, 'Water').as('cell');
    cy.get('@cell').trigger('mouseover');
    cy.get('@cell').find('.data-table-cell-edit').click();
    cy.get('.menu-container.data-table-cell-editor #typeSelectId').select('date');
    cy.get('.menu-container.data-table-cell-editor').should('exist');
    cy.get('.menu-container.data-table-cell-editor textarea').type('2024-12-12');
    cy.get('.menu-container button[bind="okButton"]').click();
    // ensure value has been changed in the grid
    cy.get('.menu-container.data-table-cell-editor').should('not.exist');
    cy.assertCellEquals(1, 'Water', '2024-12-12T00:00:00Z');
  });
});
