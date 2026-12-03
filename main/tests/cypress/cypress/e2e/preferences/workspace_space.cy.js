describe(__filename, function () {
  it('Shows available and total space for the workspace', function () {
    cy.visitOpenRefine();
    cy.intercept('GET', '**/command/core/get-workspace-space').as('workspaceSpace');
    cy.get('#project-links a').contains('Preferences').click();

    cy.wait('@workspaceSpace').its('response.body').should('include.keys', 'availableBytes', 'totalBytes');
    cy.get('#workspace-space').should('contain.text', 'Workspace disk space: ').and('contain.text', ' available of ');
  });

  it('Keeps preferences usable when the workspace space cannot be read', function () {
    cy.visitOpenRefine();
    cy.intercept('GET', '**/command/core/get-workspace-space', { statusCode: 503 });
    cy.get('#project-links a').contains('Preferences').click();

    cy.get('#workspace-space').should('have.text', 'Workspace disk space is unavailable.');
    cy.get('table.preferences').should('be.visible');
  });
});
