describe(__filename, function () {
  const duckdbFile = 'extensions/database/tests/resources/test_db.duckdb';
  const sourceTabBody = '.create-project-ui-source-selection-tab-body.selected';

  afterEach(() => {
    cy.addProjectForDeletion();
  });

  function openDuckDBConnectionForm() {
    cy.visitOpenRefine();
    cy.navigateTo('Create project');
    cy.get('#create-project-ui-source-selection-tabs > a').contains('Database').click();
    cy.get(`${sourceTabBody} select#databaseTypeSelect`).select('duckdb');
  }

  it('asks for a database file instead of server credentials for DuckDB', function () {
    openDuckDBConnectionForm();

    cy.get(`${sourceTabBody} #databaseNameLabel`).should('have.text', 'Database file');
    cy.get(`${sourceTabBody} input#initialDatabase`).should('have.attr', 'placeholder').and('contain', 'full path');
    cy.get(`${sourceTabBody} input#databaseHost`).should('not.be.visible');
    cy.get(`${sourceTabBody} input#databasePort`).should('not.be.visible');
    cy.get(`${sourceTabBody} input#databaseUser`).should('not.be.visible');
    cy.get(`${sourceTabBody} input#databasePassword`).should('not.be.visible');
  });

  it('imports a table from a DuckDB database file', function () {
    openDuckDBConnectionForm();

    cy.get(`${sourceTabBody} input#connectionName`).clear();
    cy.get(`${sourceTabBody} input#connectionName`).type('duckdb-test');
    cy.get(`${sourceTabBody} input#initialDatabase`).clear();
    cy.get(`${sourceTabBody} input#initialDatabase`).type(duckdbFile);
    cy.get(`${sourceTabBody} button#databaseConnectButton`).click();

    cy.get('#sqlEditorDiv').should('be.visible');
    cy.get('#queryTextArea').clear();
    cy.get('#queryTextArea').type('SELECT * FROM test_data');
    cy.get('#executeQueryBtn').click();

    cy.get('.database-importing-parsing-data-panel', { timeout: 10000 }).should('contain', 'frank lens');
    cy.get('.database-importing-wizard-header button[bind="createProjectButton"]').click();

    cy.waitForProjectTable();
    cy.get('.data-table').should('contain', 'frank lens');
  });
});
